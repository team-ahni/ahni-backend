package com.ahni.backend.controller;
import com.ahni.backend.config.SecurityConfiguration;
import com.ahni.backend.dto.*;
import com.ahni.backend.exception.StudentNotFoundException;
import com.ahni.backend.service.MultiMajorProgressService;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(MultiMajorProgressController.class)
@Import(SecurityConfiguration.class)
@Tag("integration")
class MultiMajorProgressControllerTest {
    @Autowired MockMvc mvc; @MockitoBean MultiMajorProgressService service; @MockitoBean JwtDecoder decoder;
    @Test void usesAuthenticatedStudentOnlyAndReturnsExplicitEmptyMode() throws Exception {
        var id=UUID.randomUUID();when(service.getProgress(id)).thenReturn(new MultiMajorProgressResponse(false,new CreditProgressResponse(new BigDecimal("126"),BigDecimal.ZERO,new BigDecimal("126"),false),List.of(),List.of(),List.of(),false));
        mvc.perform(get("/api/v1/graduation-multi-progress").with(jwt().jwt(t->t.subject(id.toString()))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.applicable").value(false)).andExpect(jsonPath("$.total.required").value(126)).andExpect(jsonPath("$.majors").isArray());
        verify(service).getProgress(id);
    }
    @Test void rejectsAnonymousAccess() throws Exception {mvc.perform(get("/api/v1/graduation-multi-progress")).andExpect(status().isUnauthorized());verifyNoInteractions(service);}
    @Test void missingProfileKeepsStableError() throws Exception {
        var id=UUID.randomUUID();when(service.getProgress(id)).thenThrow(new StudentNotFoundException());
        mvc.perform(get("/api/v1/graduation-multi-progress").with(jwt().jwt(t->t.subject(id.toString())))).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("STUDENT_NOT_FOUND"));
    }
}
