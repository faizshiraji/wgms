package com.mimebd.wgms.bridge;

import com.mimebd.wgms.config.BridgeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
@RequiredArgsConstructor
public class BridgeHttpClient {

    private final BridgeProperties properties;
    private final RestTemplate bridgeRestTemplate;

    public ResponseEntity<String> get(String path) {
        return exchange(path, HttpMethod.GET, null);
    }

    public ResponseEntity<String> post(String path) {
        return exchange(path, HttpMethod.POST, null);
    }

    private ResponseEntity<String> exchange(String path, HttpMethod method, Object body) {
        String url = properties.httpBaseUrl() + path;
        HttpEntity<Object> entity = new HttpEntity<>(body);
        try {
            return bridgeRestTemplate.exchange(url, method, entity, String.class);
        } catch (RestClientException e) {
            String json = "{\"error\":\"WhatsApp bridge unavailable\",\"message\":\""
                + escapeJson(e.getMessage()) + "\"}";
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(json);
        }
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
