package com.edushare.learningpass.chaoxing.parser;

import com.edushare.learningpass.chaoxing.dto.ChaoxingCourseDTO;
import com.edushare.learningpass.chaoxing.dto.ChaoxingFolderDTO;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习通课程列表 HTML 解析器（Jsoup）。
 *
 * <p>设计原则（需求 7.2）：不假定学习通 DOM 结构固定，采用多选择器容错；
 * 课程身份以 courseId + clazzId + personId 三键为准，不按课程名称去重。</p>
 *
 * <p>选择器以 HAR 样本中方案给出的结构为主，同时保留若干常见兜底，
 * 实际字段以开发阶段抓包验证为准。</p>
 */
@Component
public class CourseHtmlParser {

    /** 课程节点的候选选择器（按优先级） */
    private static final String[] COURSE_SELECTORS = {
            "#courseList li.course",
            "li.course",
            ".course",
            "[courseid]"
    };

    /** 文件夹节点的候选选择器 */
    private static final String[] FOLDER_SELECTORS = {
            ".folder",
            "li.folder",
            "[folderid]",
            ".folder-list li"
    };

    /**
     * 解析课程列表。
     *
     * @param html     courselistdata 返回的 HTML
     * @param baseUri  用于解析相对链接的基准地址
     * @param folderId 当前文件夹 ID（根目录为 0）
     */
    public List<ChaoxingCourseDTO> parseCourses(String html, String baseUri, String folderId) {
        List<ChaoxingCourseDTO> result = new ArrayList<>();
        if (html == null || html.isBlank()) {
            return result;
        }
        Document doc = Jsoup.parse(html, baseUri == null ? "" : baseUri);
        Elements nodes = selectFirstNonEmpty(doc, COURSE_SELECTORS);

        for (Element el : nodes) {
            ChaoxingCourseDTO course = new ChaoxingCourseDTO();
            course.setCourseId(firstNonBlank(
                    el.attr("courseId"), el.attr("data-course-id"), el.attr("data-courseid")));
            course.setClazzId(firstNonBlank(
                    el.attr("clazzId"), el.attr("classid"), el.attr("data-clazz-id"), el.attr("data-clazzid")));
            course.setPersonId(firstNonBlank(
                    el.attr("personId"), el.attr("personid"), el.attr("data-person-id"), el.attr("data-personid")));

            Element nameEl = firstPresent(el, ".course-name", ".course-info h3 a", "h3 a", ".course-title");
            if (nameEl != null) {
                course.setCourseName(attrOrText(nameEl, "title"));
            }

            Element cover = firstPresent(el, ".course-cover img", ".course-img img", "img.course-cover");
            if (cover != null) {
                String coverUrl = cover.absUrl("src");
                course.setCoverUrl(coverUrl == null || coverUrl.isBlank() ? cover.attr("src") : coverUrl);
            }

            Element link = firstPresent(el, ".course-info h3 a", "h3 a", "a.course-link");
            if (link != null) {
                String courseUrl = link.absUrl("href");
                course.setCourseUrl(courseUrl == null || courseUrl.isBlank() ? link.attr("href") : courseUrl);
            }

            // 学期/教师通常在 .course-info p 中，以 title 属性优先（比可见文本稳定）
            Elements paragraphs = el.select(".course-info p");
            if (paragraphs.isEmpty()) {
                paragraphs = el.select(".course-info span, .course-meta span, p");
            }
            if (paragraphs.size() > 0) {
                course.setSemester(attrOrText(paragraphs.get(0), "title"));
            }
            if (paragraphs.size() > 1) {
                course.setTeacher(attrOrText(paragraphs.get(1), "title"));
            }

            course.setFolderId(folderId == null ? "0" : folderId);
            // 只有字段齐全（至少课程名或课程 ID）才算有效节点，避免噪声
            if (isNotBlank(course.getCourseId()) || isNotBlank(course.getCourseName())) {
                result.add(course);
            }
        }
        return result;
    }

    /**
     * 解析文件夹节点。协议未证实，这里只做 DOM 层解析骨架：
     * 提取 folderId / folderName / parentFolderId，课程与子节点留空由上层填充。
     */
    public List<ChaoxingFolderDTO> parseFolders(String html, String baseUri, String parentFolderId) {
        List<ChaoxingFolderDTO> result = new ArrayList<>();
        if (html == null || html.isBlank()) {
            return result;
        }
        Document doc = Jsoup.parse(html, baseUri == null ? "" : baseUri);
        Elements nodes = selectFirstNonEmpty(doc, FOLDER_SELECTORS);
        for (Element el : nodes) {
            String folderId = firstNonBlank(
                    el.attr("folderId"), el.attr("folderid"), el.attr("data-folder-id"), el.attr("data-folderid"));
            if (isBlank(folderId)) {
                continue;
            }
            ChaoxingFolderDTO folder = new ChaoxingFolderDTO();
            folder.setFolderId(folderId);
            folder.setParentFolderId(parentFolderId == null ? "0" : parentFolderId);
            Element nameEl = firstPresent(el, ".folder-name", "a", "span", "h3");
            folder.setFolderName(nameEl == null ? attrOrText(el, "title") : attrOrText(nameEl, "title"));
            result.add(folder);
        }
        return result;
    }

    /**
     * 按 courseId 去重（合并同名课程的不同教学班），保留首次出现顺序。
     *
     * <p>用户 2026-12-06 决策：同一课程（courseId 相同）即使 clazzId/教学班不同，
     * 也只保留一条、只建一个开课实例，避免界面出现"数据库原理及应用"重复多条。</p>
     * <p>若 courseId 为空则退化为 clazzId + courseName，避免把不同课误并。</p>
     */
    public List<ChaoxingCourseDTO> distinctCourses(List<ChaoxingCourseDTO> courses) {
        Map<String, ChaoxingCourseDTO> map = new LinkedHashMap<>();
        for (ChaoxingCourseDTO course : courses) {
            String cid = nullToEmpty(course.getCourseId());
            String key = !cid.isEmpty()
                    ? "c_" + cid
                    : "n_" + nullToEmpty(course.getClazzId()) + "_" + nullToEmpty(course.getCourseName());
            map.putIfAbsent(key, course);
        }
        return new ArrayList<>(map.values());
    }

    /** 检测响应是否为登录跳转/异常页（不能只看 HTTP 200） */
    public boolean looksLikeLoginPage(String html) {
        if (isBlank(html)) {
            return true;
        }
        String lower = html.toLowerCase();
        return (lower.contains("login") && lower.contains("password"))
                || lower.contains("请先登录")
                || lower.contains("登录超时");
    }

    // ---------------- 内部工具 ----------------

    private Elements selectFirstNonEmpty(Document doc, String[] selectors) {
        for (String selector : selectors) {
            try {
                Elements elements = doc.select(selector);
                if (!elements.isEmpty()) {
                    return elements;
                }
            } catch (RuntimeException ignored) {
                // 非法选择器跳过，继续下一个候选
            }
        }
        return new Elements();
    }

    private Element firstPresent(Element root, String... selectors) {
        for (String selector : selectors) {
            Element el = root.selectFirst(selector);
            if (el != null) {
                return el;
            }
        }
        return null;
    }

    /** 优先取 title 属性，缺失或空白则取可见文本 */
    private String attrOrText(Element el, String attr) {
        String title = el.attr(attr);
        return isNotBlank(title) ? title.trim() : el.text().trim();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private boolean isNotBlank(String s) {
        return !isBlank(s);
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
