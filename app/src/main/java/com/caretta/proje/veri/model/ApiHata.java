package com.caretta.proje.veri.model;

import java.util.List;

/**
 * Backend bir istegi reddettiginde (ornegin 400/401/404/409) donen standart
 * hata govdesi. CarettaDepo bunu response.errorBody() icinden Gson ile parse edip
 * kullaniciya "message" alanini gosterir.
 */
public class ApiHata {

    private String timestamp;
    private int status;
    private String error;
    private String message;
    private List<String> details;

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<String> getDetails() {
        return details;
    }

    public void setDetails(List<String> details) {
        this.details = details;
    }
}
