package com.xxx.gateway.service;

import com.xxx.gateway.util.HeaderUtil;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Map;

@Service
public class ProxyService {

    @Value("${proxy.base-url}")
    private String baseUrl;

    private final OkHttpClient okHttpClient;

    public ProxyService(OkHttpClient okHttpClient) {
        this.okHttpClient = okHttpClient;
    }

    /**
     * 透传 HTTP 请求
     * @param request 原始 HTTP 请求
     * @return 透传后的响应
     * @throws IOException IO 异常
     */
    public ResponseEntity<byte[]> proxy(HttpServletRequest request) throws IOException {
        // 提取真实路径（去掉 /interface 前缀）
        String requestURI = request.getRequestURI();
        String realPath = requestURI.replaceFirst("^/interface", "");
        if (realPath.isEmpty()) {
            realPath = "/";
        }

        // 构建完整请求 URL
        StringBuilder urlBuilder = new StringBuilder(baseUrl);
        if (!baseUrl.endsWith("/") && !realPath.startsWith("/")) {
            urlBuilder.append("/");
        }
        urlBuilder.append(realPath);

        // 添加查询参数
        String queryString = request.getQueryString();
        if (queryString != null && !queryString.isEmpty()) {
            if (!urlBuilder.toString().contains("?")) {
                urlBuilder.append("?");
            } else {
                urlBuilder.append("&");
            }
            urlBuilder.append(queryString);
        }

        String url = urlBuilder.toString();
        String method = request.getMethod();
        String contentType = request.getContentType();

        // 构建 OkHttp 请求
        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .method(method, buildRequestBody(request, contentType));

        // 过滤并添加请求 Header
        HttpHeaders headers = new HttpHeaders();
        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            headers.add(name, request.getHeader(name));
        }
        HeaderUtil.filterRequestHeaders(requestBuilder, headers, contentType);

        // 发送请求
        Response response = okHttpClient.newCall(requestBuilder.build()).execute();

        // 处理响应
        try {
            // 读取响应体
            ResponseBody responseBody = response.body();
            byte[] responseBodyBytes = responseBody != null ? responseBody.bytes() : new byte[0];

            // 过滤响应 Header
            HttpHeaders filteredHeaders = HeaderUtil.filterResponseHeaders(response.headers());

            // 返回响应
            return ResponseEntity
                    .status(response.code())
                    .headers(filteredHeaders)
                    .body(responseBodyBytes);
        } finally {
            // 确保响应关闭
            if (response != null) {
                response.close();
            }
        }
    }

    /**
     * 构建请求体
     * @param request 原始 HTTP 请求
     * @param contentType 内容类型
     * @return OkHttp RequestBody
     * @throws IOException IO 异常
     */
    private RequestBody buildRequestBody(HttpServletRequest request, String contentType) throws IOException {
        // GET 请求不需要请求体
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            return null;
        }

        // 根据 Content-Type 构建不同的请求体
        if (contentType == null) {
            return null;
        }

        if (contentType.startsWith("application/json")) {
            // JSON 请求：从 InputStream 读取
            try (InputStream inputStream = request.getInputStream()) {
                byte[] bytes = inputStream.readAllBytes();
                return RequestBody.create(bytes, MediaType.parse(contentType));
            }
        } else if (contentType.startsWith("application/x-www-form-urlencoded")) {
            // 表单请求：从 request.getParameterMap() 构建
            FormBody.Builder formBodyBuilder = new FormBody.Builder();
            Map<String, String[]> parameterMap = request.getParameterMap();
            for (Map.Entry<String, String[]> entry : parameterMap.entrySet()) {
                String name = entry.getKey();
                for (String value : entry.getValue()) {
                    formBodyBuilder.add(name, value);
                }
            }
            return formBodyBuilder.build();
        } else if (contentType.startsWith("multipart/form-data")) {
            // 文件上传：处理 MultipartHttpServletRequest
            if (request instanceof MultipartHttpServletRequest) {
                MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
                MultipartBody.Builder multipartBodyBuilder = new MultipartBody.Builder()
                        .setType(MultipartBody.FORM);

                // 添加普通表单字段
                for (Map.Entry<String, String[]> entry : multipartRequest.getParameterMap().entrySet()) {
                    String name = entry.getKey();
                    for (String value : entry.getValue()) {
                        multipartBodyBuilder.addFormDataPart(name, value);
                    }
                }

                // 添加文件字段
                for (Map.Entry<String, MultipartFile> entry : multipartRequest.getFileMap().entrySet()) {
                    String name = entry.getKey();
                    MultipartFile file = entry.getValue();
                    if (file != null && !file.isEmpty()) {
                        // 构建文件请求体，保留文件名
                        RequestBody fileBody = RequestBody.create(
                                file.getBytes(),
                                MediaType.parse(file.getContentType())
                        );
                        multipartBodyBuilder.addFormDataPart(name, file.getOriginalFilename(), fileBody);
                    }
                }

                return multipartBodyBuilder.build();
            }
        }

        // 其他类型：从 InputStream 读取
        try (InputStream inputStream = request.getInputStream()) {
            byte[] bytes = inputStream.readAllBytes();
            return RequestBody.create(bytes, MediaType.parse(contentType));
        }
    }
}