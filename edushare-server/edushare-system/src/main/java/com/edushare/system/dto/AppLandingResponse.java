package com.edushare.system.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** App 宣传页（落地页）响应 */
@Data
public class AppLandingResponse {
    private String appName;
    private String tagline;
    private String intro;
    private String developerTeam;
    /** 网页版入口地址 */
    private String webUrl;
    /** 应用截图（配宣传语） */
    private List<AppScreenshot> screenshots = new ArrayList<>();
    /** 当前最新发布版本 */
    private AppReleaseResponse latest;
    /** 历史更新日志（按版本号倒序） */
    private List<AppReleaseResponse> history = new ArrayList<>();
}
