package com.edushare.system.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** App 宣传页配置保存请求 */
@Data
public class AppLandingConfigSaveRequest {
    private String appName;
    private String tagline;
    private String intro;
    private String developerTeam;
    private String webUrl;
    private List<AppScreenshot> screenshots = new ArrayList<>();
}
