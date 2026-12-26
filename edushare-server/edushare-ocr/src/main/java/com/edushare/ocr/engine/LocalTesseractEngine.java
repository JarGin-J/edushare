package com.edushare.ocr.engine;

import com.edushare.ocr.config.OcrProperties;
import com.edushare.ocr.dto.OcrResult;
import com.edushare.ocr.preprocess.ImagePreprocessor;
import net.sourceforge.tess4j.Tesseract;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

/**
 * 本地 OCR 引擎（重点模块）：基于 Tess4J（Tesseract 4/5 原生库的 Java 封装）。
 *
 * 设计要点：
 *  1) 完全本地运行，不依赖外网、不上传图片、不消耗 API Key —— 适合笔记/学习场景的隐私要求。
 *  2) 训练数据可替换：把 *.traineddata 放进 tessdata 目录即可切换/扩展语言，无需改代码。
 *  3) 识别前做纯 Java 预处理（灰度+自动对比度+Otsu 二值化+缩放），显著提升拍照图识别率。
 *  4) 线程安全：Tesseract 实例非线程安全，用 synchronized 串行化 doOCR 调用。
 *  5) 优雅降级：训练数据缺失时 available()=false，不阻断应用启动，由服务层决定降级到 API。
 */
@Component
public class LocalTesseractEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(LocalTesseractEngine.class);

    private final OcrProperties props;
    private final ImagePreprocessor preprocessor;
    private Tesseract tesseract;
    private volatile boolean initialized = false;
    private String initError = null;

    public LocalTesseractEngine(OcrProperties props, ImagePreprocessor preprocessor) {
        this.props = props;
        this.preprocessor = preprocessor;
    }

    @PostConstruct
    public void init() {
        try {
            Tesseract t = new Tesseract();
            t.setDatapath(resolveDataPath());
            t.setLanguage(props.getLanguage() == null || props.getLanguage().isBlank() ? "eng" : props.getLanguage());
            // 反射设置引擎模式/页面分割模式，兼容 Tess4J 4.x(枚举) 与 5.x(int) 的 API 差异
            setIntMethod(t, "setOcrEngineMode", props.getOem());
            setIntMethod(t, "setPageSegMode", props.getPsm());
            this.tesseract = t;
            this.initialized = true;
            log.info("本地 OCR 引擎初始化完成：datapath={}, language={}, oem={}, psm={}",
                    resolveDataPath(), props.getLanguage(), props.getOem(), props.getPsm());
        } catch (Throwable e) {
            // 原生库缺失等：不抛异常，保持应用可启动
            this.initError = e.getMessage();
            log.warn("本地 OCR 引擎初始化失败（可降级到 API）：{}", e.getMessage());
        }
    }

    @Override
    public String name() { return "local"; }

    @Override
    public boolean available() {
        if (!initialized || tesseract == null) return false;
        // 训练数据就绪检查：language 用 + 连接，要求每个语言文件都存在
        String lang = props.getLanguage() == null ? "eng" : props.getLanguage();
        File dir = new File(resolveDataPath());
        for (String one : lang.split("\\+")) {
            if (one.isBlank()) continue;
            File data = new File(dir, one.trim() + ".traineddata");
            if (!data.isFile()) {
                log.warn("缺少 Tesseract 训练数据：{}（放置到 tessdata 目录后可启用）", data.getAbsolutePath());
                return false;
            }
        }
        return true;
    }

    /** 供状态接口展示初始化/训练数据诊断信息 */
    public String diagnostic() {
        if (!initialized) return "引擎未初始化：" + initError;
        String lang = props.getLanguage() == null ? "eng" : props.getLanguage();
        File dir = new File(resolveDataPath());
        StringBuilder sb = new StringBuilder("datapath=").append(dir.getAbsolutePath()).append(", languages=");
        for (String one : lang.split("\\+")) {
            if (one.isBlank()) continue;
            File data = new File(dir, one.trim() + ".traineddata");
            sb.append(one.trim()).append(data.isFile() ? "(OK)" : "(缺失)").append(" ");
        }
        return sb.toString().trim();
    }

    @Override
    public OcrResult recognize(byte[] imageBytes, Boolean preprocessOverride, Integer psmOverride) throws Exception {
        if (!available()) {
            throw new IllegalStateException("本地 OCR 引擎不可用：" + diagnostic());
        }
        long start = System.currentTimeMillis();
        BufferedImage decoded = preprocessor.decode(imageBytes);
        boolean doPreprocess = preprocessOverride != null ? preprocessOverride : props.isPreprocess();
        BufferedImage input = doPreprocess ? preprocessor.preprocess(decoded, props.getScale(), true) : decoded;

        String text;
        double confidence = -1;
        // Tesseract 非线程安全：串行化识别调用
        synchronized (tesseract) {
            // 运行期重新对齐 datapath（用户可能在启动后才放入训练数据）
            tesseract.setDatapath(resolveDataPath());
            if (psmOverride != null) {
                setIntMethod(tesseract, "setPageSegMode", psmOverride);
            }
            text = tesseract.doOCR(input);
            // Tess4J 各版本 getConfidence() 签名不一致（部分版本无此方法），
            // 用反射安全读取：有则取，无则保持 -1，确保任何版本都能编译运行。
            confidence = readConfidence();
        }
        if (text == null) text = "";

        OcrResult r = new OcrResult();
        r.setEngine("local");
        r.setModel(props.getLanguage());
        r.setText(text.trim());
        r.setLines(preprocessor.splitLines(text));
        r.setConfidence(confidence);
        r.setElapsedMs(System.currentTimeMillis() - start);
        return r;
    }

    /**
     * 反射调用单个 int 参数的 setter，兼容 setOcrEngineMode/setPageSegMode 在不同
     * Tess4J 版本里的 int 或枚举参数签名；找不到对应重载时静默跳过（用库默认值）。
     */
    private void setIntMethod(Tesseract target, String methodName, int value) {
        try {
            for (java.lang.reflect.Method m : target.getClass().getMethods()) {
                if (!m.getName().equals(methodName) || m.getParameterCount() != 1) continue;
                Class<?> pt = m.getParameterTypes()[0];
                if (pt == int.class || pt == Integer.class) {
                    m.invoke(target, value);
                    return;
                }
                if (pt.isEnum()) {
                    Object[] consts = pt.getEnumConstants();
                    if (consts != null && consts.length > 0) {
                        int idx = Math.max(0, Math.min(value, consts.length - 1));
                        m.invoke(target, consts[idx]);
                        return;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("设置 {} 失败（用默认值）：{}", methodName, e.getMessage());
        }
    }

    /**
     * 反射读取识别置信度，兼容 Tess4J 版本差异。
     * 某些版本 Tesseract 无公开 getConfidence()、或返回 Integer/int，统一转 double；读不到返回 -1。
     */
    private double readConfidence() {
        try {
            java.lang.reflect.Method m = tesseract.getClass().getMethod("getConfidence");
            Object v = m.invoke(tesseract);
            if (v instanceof Number) return ((Number) v).doubleValue();
        } catch (NoSuchMethodException e) {
            // 该版本无此方法，忽略
        } catch (Exception e) {
            log.debug("读取 OCR 置信度失败（忽略）：{}", e.getMessage());
        }
        return -1;
    }

    /**
     * 智能定位 tessdata 目录（训练数据放哪都能找到），按优先级依次探测：
     *  1) 配置的路径（默认 ./tessdata，工作目录下）；
     *  2) 本模块源码资源目录 ./edushare-ocr/src/main/resources/tessdata；
     *  3) 编译输出 ./edushare-ocr/target/classes/tessdata；
     *  4) classpath 下的 tessdata（jar 内不适用，仅开发态 file: 协议）。
     * 命中含 *.traineddata 的第一个目录；都不中则返回配置路径供诊断显示。
     */
    private String resolveDataPath() {
        String p = props.getTessdataPath();
        if (p == null || p.isBlank()) p = "./tessdata";
        File configured = new File(p);
        if (hasLanguageFiles(configured)) return toDirPath(configured);

        String[] candidates = {
                "./edushare-ocr/src/main/resources/tessdata",
                "./edushare-ocr/target/classes/tessdata",
                "./src/main/resources/tessdata",
                "./target/classes/tessdata"
        };
        for (String c : candidates) {
            File dir = new File(c);
            if (hasLanguageFiles(dir)) {
                log.info("从候选目录找到训练数据：{}", dir.getAbsolutePath());
                return toDirPath(dir);
            }
        }

        try {
            java.net.URL url = getClass().getClassLoader().getResource("tessdata");
            if (url != null && "file".equalsIgnoreCase(url.getProtocol())) {
                File cp = new File(url.toURI());
                if (hasLanguageFiles(cp)) {
                    log.info("从 classpath 找到训练数据目录：{}", cp.getAbsolutePath());
                    return toDirPath(cp);
                }
            }
        } catch (Exception e) {
            log.debug("classpath 定位 tessdata 失败：{}", e.getMessage());
        }
        return toDirPath(configured);
    }

    /** 目录里是否至少有一个所需语言的 .traineddata 文件 */
    private boolean hasLanguageFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return false;
        String lang = props.getLanguage() == null ? "eng" : props.getLanguage();
        for (String one : lang.split("\\+")) {
            if (one.isBlank()) continue;
            if (new File(dir, one.trim() + ".traineddata").isFile()) return true;
        }
        return false;
    }

    private String toDirPath(File f) {
        String abs = f.getAbsolutePath();
        return abs.endsWith(File.separator) ? abs : abs + File.separator;
    }
}
