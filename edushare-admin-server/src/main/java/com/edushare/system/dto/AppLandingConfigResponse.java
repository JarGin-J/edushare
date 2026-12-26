package com.edushare.system.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** App 宣传页配置（管理端读取） */
@Data
public class AppLandingConfigResponse {
    private String appName;
    private String tagline;
    private String intro;
    private String developerTeam;
    private String webUrl;
    private List<AppScreenshot> screenshots = new ArrayList<>();
}
