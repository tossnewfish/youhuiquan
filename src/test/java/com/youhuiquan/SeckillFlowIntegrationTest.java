package com.youhuiquan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.youhuiquan.message.dto.OrderCreateEvent;
import com.youhuiquan.message.dto.OrderTimeoutEvent;
import com.youhuiquan.message.service.OutboxMessageService;
import com.youhuiquan.order.entity.OrderStatus;
import com.youhuiquan.order.repository.CouponOrderRepository;
import com.youhuiquan.order.service.OrderService;
import com.youhuiquan.seckill.service.SeckillRedisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeckillFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderService orderService;

    @Autowired
    private CouponOrderRepository orderRepository;

    @MockBean
    private SeckillRedisService seckillRedisService;

    @MockBean
    private OutboxMessageService outboxMessageService;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
    }

    @Test
    void should_complete_pay_flow_and_keep_paid_after_timeout_event() throws Exception {
        UserContext user = registerAndLogin(uniqueName("userA"), "123456");
        String adminToken = login("admin", "admin123");

        long activityId = createAndPublishActivity(adminToken, 2);
        String orderNo = createOrderForUser(user, activityId);

        mockMvc.perform(get("/api/orders/{orderNo}", orderNo)
                        .header("Authorization", "Bearer " + user.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.UNPAID.name()));

        mockMvc.perform(post("/api/orders/{orderNo}/pay", orderNo)
                        .header("Authorization", "Bearer " + user.token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"SUCCESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.PAID.name()));

        orderService.handleOrderTimeout(new OrderTimeoutEvent(orderNo));

        mockMvc.perform(get("/api/orders/{orderNo}", orderNo)
                        .header("Authorization", "Bearer " + user.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.PAID.name()));
    }

    @Test
    void should_cancel_unpaid_order_and_restock() throws Exception {
        UserContext user = registerAndLogin(uniqueName("userB"), "123456");
        String adminToken = login("admin", "admin123");
        long activityId = createAndPublishActivity(adminToken, 1);

        String orderNo = createOrderForUser(user, activityId);

        orderService.handleOrderTimeout(new OrderTimeoutEvent(orderNo));

        mockMvc.perform(get("/api/orders/{orderNo}", orderNo)
                        .header("Authorization", "Bearer " + user.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.CANCELED.name()));

        verify(seckillRedisService).releaseAfterCancel(activityId, user.userId);
    }

    @Test
    void should_keep_unpaid_after_fail_pay_then_cancel_on_timeout() throws Exception {
        UserContext user = registerAndLogin(uniqueName("userC"), "123456");
        String adminToken = login("admin", "admin123");
        long activityId = createAndPublishActivity(adminToken, 1);

        String orderNo = createOrderForUser(user, activityId);

        mockMvc.perform(post("/api/orders/{orderNo}/pay", orderNo)
                        .header("Authorization", "Bearer " + user.token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"FAIL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.UNPAID.name()))
                .andExpect(jsonPath("$.data.payResult").value("FAIL"));

        orderService.handleOrderTimeout(new OrderTimeoutEvent(orderNo));

        mockMvc.perform(get("/api/orders/{orderNo}", orderNo)
                        .header("Authorization", "Bearer " + user.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(OrderStatus.CANCELED.name()));
    }

    @Test
    void should_forbid_accessing_other_users_order() throws Exception {
        UserContext userA = registerAndLogin(uniqueName("userD"), "123456");
        UserContext userB = registerAndLogin(uniqueName("userE"), "123456");
        String adminToken = login("admin", "admin123");
        long activityId = createAndPublishActivity(adminToken, 2);

        String orderNo = createOrderForUser(userA, activityId);

        mockMvc.perform(get("/api/orders/{orderNo}", orderNo)
                        .header("Authorization", "Bearer " + userB.token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("No permission to access this order"));
    }

    @Test
    void should_forbid_non_admin_creating_activity() throws Exception {
        UserContext user = registerAndLogin(uniqueName("userF"), "123456");
        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end = LocalDateTime.now().plusHours(6);
        String body = "{\"title\":\"not-allowed\",\"description\":\"demo\",\"totalStock\":1," +
                "\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}";

        mockMvc.perform(post("/api/admin/activities")
                        .header("Authorization", "Bearer " + user.token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    private String createOrderForUser(UserContext user, long activityId) throws Exception {
        when(seckillRedisService.attemptReserve(activityId, user.userId)).thenReturn(1L);

        String seckillResp = mockMvc.perform(post("/api/seckill/{id}/attempt", activityId)
                        .header("Authorization", "Bearer " + user.token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String orderNo = objectMapper.readTree(seckillResp).path("data").path("orderNo").asText();
        orderService.handleOrderCreate(new OrderCreateEvent(orderNo, user.userId, activityId));
        return orderNo;
    }

    private UserContext registerAndLogin(String username, String password) throws Exception {
        String registerBody = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        String registerResp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode registerNode = objectMapper.readTree(registerResp).path("data");
        long userId = registerNode.path("userId").asLong();
        String token = registerNode.path("token").asText();
        return new UserContext(userId, token);
    }

    private String login(String username, String password) throws Exception {
        String loginBody = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        String loginResp = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(loginResp).path("data").path("token").asText();
    }

    private long createAndPublishActivity(String adminToken, int stock) throws Exception {
        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end = LocalDateTime.now().plusHours(6);
        String body = "{\"title\":\"coupon\",\"description\":\"demo\",\"totalStock\":" + stock +
                ",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}";

        String createResp = mockMvc.perform(post("/api/admin/activities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        long id = objectMapper.readTree(createResp).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/activities/{id}/publish", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        return id;
    }

    private String uniqueName(String prefix) {
        return prefix + System.currentTimeMillis();
    }

    private record UserContext(long userId, String token) {
    }
}
