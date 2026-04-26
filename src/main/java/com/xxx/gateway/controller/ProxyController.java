package com.xxx.gateway.controller;

import com.xxx.gateway.service.ProxyService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

@RestController
public class ProxyController {

    private final ProxyService proxyService;

    public ProxyController(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    /**
     * 统一入口，处理所有 /interface/** 的请求
     * @param request 原始 HTTP 请求
     * @return 透传后的响应
     */
    @RequestMapping("/interface/**")
    public ResponseEntity<byte[]> proxy(HttpServletRequest request) {
        try {
            // 调用服务进行透传
            return proxyService.proxy(request);
        } catch (IOException e) {
            // 处理异常，返回 500 错误
            return ResponseEntity.status(500).body(e.getMessage().getBytes());
        } catch (Exception e) {
            // 处理其他异常
            return ResponseEntity.status(500).body("Internal server error".getBytes());
        }
    }
}