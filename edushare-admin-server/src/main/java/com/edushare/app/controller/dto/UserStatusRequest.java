package com.edushare.app.controller.dto;

/** PUT /users/{id}/status 请求体。 */
public class UserStatusRequest {

    private Integer status;

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
