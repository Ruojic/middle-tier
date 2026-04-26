package com.xxx.gateway.util;

import okhttp3.Headers;
import okhttp3.Request.Builder;
import org.springframework.http.HttpHeaders;

import java.util.HashSet;
import java.util.Set;

public class HeaderUtil {

    // 需要移除的传输层 Header
    private static final Set<String> TRANSPORT_HEADERS = new HashSet<>();

    static {
        TRANSPORT_HEADERS.add("content-length");
        TRANSPORT_HEADERS.add("transfer-encoding");
        TRANSPORT_HEADERS.add("connection");
        TRANSPORT_HEADERS.add("host");
        TRANSPORT_HEADERS.add("keep-alive");
    }

    /**
     * 过滤请求 Header
     * @param requestBuilder OkHttp 请求构建器
     * @param headers 原始请求 Header
     * @param contentType 内容类型
     */
    public static void filterRequestHeaders(Builder requestBuilder, HttpHeaders headers, String contentType) {
        for (String name : headers.keySet()) {
            String lowerName = name.toLowerCase();
            // 过滤传输层 Header
            if (TRANSPORT_HEADERS.contains(lowerName)) {
                continue;
            }
            // 特殊处理 content-type：multipart/form-data 不透传
            if ("content-type".equals(lowerName) && contentType != null && contentType.startsWith("multipart/form-data")) {
                continue;
            }
            // 透传其他 Header
            for (String value : headers.get(name)) {
                requestBuilder.addHeader(name, value);
            }
        }
    }

    /**
     * 过滤响应 Header
     * @param responseHeaders OkHttp 响应 Header
     * @return 过滤后的 Spring HttpHeaders
     */
    public static HttpHeaders filterResponseHeaders(Headers responseHeaders) {
        HttpHeaders filteredHeaders = new HttpHeaders();
        for (int i = 0; i < responseHeaders.size(); i++) {
            String name = responseHeaders.name(i);
            String lowerName = name.toLowerCase();
            // 过滤传输层 Header
            if (TRANSPORT_HEADERS.contains(lowerName)) {
                continue;
            }
            // 透传其他 Header
            filteredHeaders.add(name, responseHeaders.value(i));
        }
        return filteredHeaders;
    }
}