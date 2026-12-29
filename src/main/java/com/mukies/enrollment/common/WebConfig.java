package com.mukies.enrollment.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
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
}
