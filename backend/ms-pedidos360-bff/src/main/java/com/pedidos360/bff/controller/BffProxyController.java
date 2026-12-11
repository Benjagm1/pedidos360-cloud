package com.pedidos360.bff.controller;

import com.pedidos360.bff.config.BffRoutingConfig.ServiceUrlsProperties;
import com.pedidos360.bff.service.BffProxyService;
import com.pedidos360.security.JwtUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@Tag(name = "Pedidos360 BFF Gateway", description = "Enrutamiento centralizado y propagación de JWT Amazon Cognito hacia los microservicios internos")
public class BffProxyController {

    private final BffProxyService proxyService;
    private final ServiceUrlsProperties urls;

    public BffProxyController(BffProxyService proxyService, ServiceUrlsProperties urls) {
        this.proxyService = proxyService;
        this.urls = urls;
    }

    @GetMapping("/api/bff/me")
    @Operation(summary = "Perfil autenticado Cognito", description = "Retorna identidad, email y roles extraídos del JWT de Amazon Cognito")
    public ResponseEntity<Map<String, Object>> currentUser() {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("sub", JwtUserContext.getSubject().orElse(null));
        profile.put("username", JwtUserContext.getUsername().orElse(null));
        profile.put("email", JwtUserContext.getEmail().orElse(null));
        profile.put("roles", JwtUserContext.getRoles());

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("ok", true);
        envelope.put("statusCode", 200);
        envelope.put("message", "Usuario autenticado en Amazon Cognito.");
        envelope.put("data", profile);
        envelope.put("count", 1L);
        return ResponseEntity.ok(envelope);
    }

    @RequestMapping({"/api/orders", "/api/orders/**"})
    @Operation(summary = "Proxy -> ms-pedidos360-orders", description = "Enruta /api/orders/** hacia ms-pedidos360-orders:8081")
    public ResponseEntity<byte[]> proxyOrders(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.ordersUrl(), request, body);
    }

    @RequestMapping({"/api/catalog", "/api/catalog/**"})
    @Operation(summary = "Proxy -> ms-pedidos360-catalog", description = "Enruta /api/catalog/** hacia ms-pedidos360-catalog:8082")
    public ResponseEntity<byte[]> proxyCatalog(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.catalogUrl(), request, body);
    }

    @RequestMapping({"/api/notify", "/api/notify/**"})
    @Operation(summary = "Proxy -> ms-pedidos360-notify", description = "Enruta /api/notify/** hacia ms-pedidos360-notify:8083")
    public ResponseEntity<byte[]> proxyNotify(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.notifyUrl(), request, body);
    }

    @RequestMapping({"/api/report", "/api/report/**"})
    @PreAuthorize("hasRole('Admin')")
    @Operation(summary = "Proxy -> ms-pedidos360-report", description = "Enruta /api/report/** hacia ms-pedidos360-report:8084 (rol Admin)")
    public ResponseEntity<byte[]> proxyReport(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.reportUrl(), request, body);
    }

    @RequestMapping({"/api/audit", "/api/audit/**"})
    @PreAuthorize("hasAnyRole('Admin', 'Auditor')")
    @Operation(summary = "Proxy -> ms-pedidos360-audit", description = "Enruta /api/audit/** hacia ms-pedidos360-audit:8085 (roles Admin, Auditor)")
    public ResponseEntity<byte[]> proxyAudit(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.auditUrl(), request, body);
    }

    @RequestMapping({"/api/admin/mq", "/api/admin/mq/**"})
    @PreAuthorize("hasRole('Admin')")
    @Operation(summary = "Proxy -> ms-pedidos360-mq-admin", description = "Enruta /api/admin/mq/** hacia ms-pedidos360-mq-admin:8086 (rol Admin)")
    public ResponseEntity<byte[]> proxyMqAdmin(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.mqAdminUrl(), request, body);
    }

    @RequestMapping({"/api/admin/kafka", "/api/admin/kafka/**"})
    @PreAuthorize("hasRole('Admin')")
    @Operation(summary = "Proxy -> ms-pedidos360-kafka-admin", description = "Enruta /api/admin/kafka/** hacia ms-pedidos360-kafka-admin:8087 (rol Admin)")
    public ResponseEntity<byte[]> proxyKafkaAdmin(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return proxyService.forward(urls.kafkaAdminUrl(), request, body);
    }
}
