package com.edushare.learningpass.chaoxing.service;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.learningpass.chaoxing.dto.ChaoxingCourseDTO;
import com.edushare.learningpass.chaoxing.dto.ChaoxingCourseResult;
import com.edushare.learningpass.chaoxing.dto.ChaoxingFolderDTO;
import com.edushare.learningpass.chaoxing.parser.CourseHtmlParser;
import com.edushare.learningpass.chaoxing.session.ChaoxingSession;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习通课程抓取服务。
 *
 * <p>已证实能力：根目录 courselistdata 请求（courseFolderId=0）。</p>
 * <p>未证实能力：文件夹内部课程的请求协议——因此这里只提供带防护的递归骨架，
 * 不编造接口；folder 遍历默认只做 DOM 解析，不主动请求子文件夹。</p>
 */
@Service
public class ChaoxingCourseFetchService {

    private static final String COURSE_URL =
            "https://mooc1-1.chaoxing.com/mooc-ans/visit/courselistdata";

    /** 浏览器 UA：学习通对 Java/17 默认 UA 会 302 到登录页。 */
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
                    "Chrome/120.0.0.0 Mobile Safari/537.36";

    /** 递归深度上限（防循环 + 防频繁请求） */
    private static final int MAX_DEPTH = 3;

    private final CourseHtmlParser parser;

    public ChaoxingCourseFetchService(CourseHtmlParser parser) {
        this.parser = parser;
    }

    /**
     * 抓取课程并输出统一 JSON 结构。
     *
     * @param session 已导入 Cookie 的学习通会话
     * @param recursive 是否递归文件夹（协议未证实，当前仅保留骨架，传 true 也只解析已返回 HTML 中的文件夹节点）
     */
    public ChaoxingCourseResult fetchCourses(ChaoxingSession session, boolean recursive) {
        if (session == null) {
            return ChaoxingCourseResult.fail("学习通会话不存在或已过期，请重新导入 Cookie");
        }
        try {
            // 1. 根目录课程（已由 HAR 证实）
            String html = requestCourseList(session, "0");
            if (parser.looksLikeLoginPage(html)) {
                return ChaoxingCourseResult.fail("学习通会话已失效或返回登录页，请重新导入 Cookie");
            }

            List<ChaoxingCourseDTO> allCourses = new ArrayList<>();
            List<ChaoxingFolderDTO> folders = new ArrayList<>();

            // 根目录课程
            List<ChaoxingCourseDTO> rootCourses = parser.parseCourses(html, COURSE_URL, "0");
            allCourses.addAll(rootCourses);

            ChaoxingFolderDTO root = new ChaoxingFolderDTO();
            root.setFolderId("0");
            root.setFolderName("全部课程");
            root.setParentFolderId(null);
            root.setCourses(new ArrayList<>(rootCourses));

            // 2. 文件夹层级（DOM 解析骨架，未证实请求协议前不主动发子文件夹请求）
            List<ChaoxingFolderDTO> childFolders = parser.parseFolders(html, COURSE_URL, "0");
            if (recursive) {
                // 遍历骨架：当前只把已解析出的文件夹挂到根下，真正请求需抓包确认后填入 fetchFolder()
                for (ChaoxingFolderDTO folder : childFolders) {
                    fetchFolderSkeleton(session, folder, 1, allCourses);
                }
            }
            root.setChildren(new ArrayList<>(childFolders));
            folders.add(root);

            // 3. 去重 + 汇总
            List<ChaoxingCourseDTO> distinct = parser.distinctCourses(allCourses);
            ChaoxingCourseResult result = new ChaoxingCourseResult();
            result.setSuccess(true);
            result.setMessage(recursive
                    ? "根目录已抓取；文件夹遍历协议待抓包确认，当前仅解析 DOM 中已出现的文件夹节点"
                    : "根目录课程抓取成功");
            result.setTotal(distinct.size());
            result.setFolders(folders);
            result.setCourses(distinct);
            return result;
        } catch (BizException e) {
            return ChaoxingCourseResult.fail(e.getMessage());
        } catch (Exception e) {
            return ChaoxingCourseResult.fail("抓取学习通课程失败：" + e.getMessage());
        }
    }

    /**
     * 文件夹遍历骨架（带防护）。
     *
     * <p>重要：requestFolder / parseFolders 的具体协议尚未经 HAR 证实，
     * 这里不发起子文件夹请求、不编造接口；仅保留深度/去重/频率防护结构，
     * 待实际抓包确认 requestFolder(folderId) 后按注释位置补齐。</p>
     */
    private void fetchFolderSkeleton(ChaoxingSession session, ChaoxingFolderDTO folder,
                                     int depth, List<ChaoxingCourseDTO> allCourses) {
        if (depth > MAX_DEPTH || folder == null) {
            return;
        }
        // TODO(抓包确认后启用)：String html = requestCourseList(session, folder.getFolderId());
        // TODO(抓包确认后启用)：allCourses.addAll(parser.parseCourses(html, COURSE_URL, folder.getFolderId()));
        // TODO(抓包确认后启用)：递归 folder.getChildren()（需维护 visitedFolderIds 防循环、访问间隔限频）
    }

    /** 请求 courselistdata（已证实的根目录协议；folderId 参数预留，未证实前仅传 0） */
    private String requestCourseList(ChaoxingSession session, String courseFolderId) throws Exception {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("courseType", "1");
        params.put("courseFolderId", courseFolderId == null ? "0" : courseFolderId);
        params.put("baseEducation", "0");
        params.put("superstarClass", "");
        params.put("courseFolderSize", "1");

        String form = params.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .reduce((a, b) -> a + "&" + b)
                .orElse("");

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(COURSE_URL))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", "https://mooc1-1.chaoxing.com")
                .header("Referer", session.getReferer())
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/json,*/*")
                .timeout(Duration.ofSeconds(20));
        // 原样发送浏览器 Cookie 头（不经 HttpCookie 重建，避免丢失会话关键 Cookie）。
        String rawCookie = session.getRawCookieHeader();
        if (rawCookie != null && !rawCookie.isBlank()) {
            builder.header("Cookie", rawCookie);
        }
        HttpRequest request = builder.POST(HttpRequest.BodyPublishers.ofString(form)).build();

        // 禁用自动重定向，自己判定 3xx：跟随重定向会丢 Cookie/.method，且无法诊断登录跳转。
        HttpResponse<String> response = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(15))
                .build()
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (response.statusCode() >= 300 && response.statusCode() < 400) {
            String location = response.headers().firstValue("Location").orElse("(无)");
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "获取课程失败，HTTP：" + response.statusCode()
                            + "，重定向到：" + location
                            + "（若为登录页，说明会话 Cookie 失效或不完整，请重新从浏览器复制完整 Cookie）");
        }
        if (response.statusCode() != 200) {
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "获取课程失败，HTTP：" + response.statusCode());
        }
        return response.body();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
