package com.enterprise.keycloak.federation.protocol;

/**
 * Exception thrown when protocol-specific operations fail.
 */
public class ProtocolException extends Exception {
    
    private final String protocolType;
    private final String errorCode;
    
    public ProtocolException(String message) {
        super(message);
        this.protocolType = null;
        this.errorCode = null;
    }
    
    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
        this.protocolType = null;
        this.errorCode = null;
    }
    
    public ProtocolException(String protocolType, String errorCode, String message) {
        super(message);
        this.protocolType = protocolType;
        this.errorCode = errorCode;
    }
    
    public ProtocolException(String protocolType, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.protocolType = protocolType;
        this.errorCode = errorCode;
    }
    
    public String getProtocolType() {
        return protocolType;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}
