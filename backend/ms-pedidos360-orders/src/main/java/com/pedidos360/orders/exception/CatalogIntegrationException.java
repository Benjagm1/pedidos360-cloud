package com.pedidos360.orders.exception;

public class CatalogIntegrationException extends RuntimeException {
    private final int upstreamStatus;

    public CatalogIntegrationException(String message, int upstreamStatus) {
        super(message);
        this.upstreamStatus = upstreamStatus;
    }

    public int getUpstreamStatus() {
        return upstreamStatus;
    }
}
