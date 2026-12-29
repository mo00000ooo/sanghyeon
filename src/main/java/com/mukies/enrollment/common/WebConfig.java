package com.mukies.enrollment.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    /**
     * 응답은 언제나 JSON이다. Accept를 따르면 JSON을 받지 않는다는 신청이 저장까지 끝난 뒤에 406으로 응답해,
     * 학생은 실패한 줄 알지만 실제로는 신청되어 있다.
     */
    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer.ignoreAcceptHeader(true).defaultContentType(MediaType.APPLICATION_JSON);
    }

    /** 화면은 다른 주소에서 호출한다. 인증도 쿠키도 없으므로 모든 출처를 허용해도 새로 노출되는 것이 없다(Q-24). */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins("*")
                .allowedMethods("GET", "POST", "DELETE")
                .exposedHeaders(HttpHeaders.LOCATION, HttpHeaders.RETRY_AFTER);
    }
}
