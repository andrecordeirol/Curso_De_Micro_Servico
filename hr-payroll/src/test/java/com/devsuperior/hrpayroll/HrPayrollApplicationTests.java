package com.devsuperior.hrpayroll;

import com.devsuperior.hrpayroll.entities.Worker;
import com.devsuperior.hrpayroll.feignClients.WorkerFeignClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HrPayrollApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WorkerFeignClient workerFeignClient;

    @Test
    void contextLoads() {
    }

    @Test
    void getPaymentShouldReturnCalculatedTotal() throws Exception {
        when(workerFeignClient.findById(1L))
                .thenReturn(ResponseEntity.ok(new Worker(1L, "Bob", 200.0)));

        mockMvc.perform(get("/payment/1/days/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bob"))
                .andExpect(jsonPath("$.total").value(1000.0));
    }

    @Test
    void getPaymentShouldTriggerFallbackWhenWorkerServiceFails() throws Exception {
        when(workerFeignClient.findById(99L))
                .thenThrow(new RuntimeException("Service unavailable"));

        mockMvc.perform(get("/payment/99/days/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Brann"))
                .andExpect(jsonPath("$.total").value(1200.0));
    }
}
