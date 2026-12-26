package com.edushare.ocr.preprocess;

import org.springframework.stereotype.Component;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Locale;

/**
 * 图片预处理：纯 Java BufferedImage 实现，不引入 OpenCV 原生库，降低部署风险。
 * 处理链：加载 → 灰度化 → 自动对比度 → Otsu 二值化 → 按比例放大。
 * 这些步骤对扫描件/拍照笔记的识别率提升显著。
 */
@Component
public class ImagePreprocessor {

    /**
     * 识别图片格式并解码。
     * 支持 data:image/...;base64,xxx 前缀与纯 base64。
     */
    public BufferedImage decode(String imageBase64) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            throw new IllegalArgumentException("图片数据为空");
        }
        String b64 = imageBase64;
        int comma = b64.indexOf(',');
        if (b64.startsWith("data:") && comma > 0) {
            b64 = b64.substring(comma + 1);
        }
        byte[] bytes;
        try {
            bytes = java.util.Base64.getDecoder().decode(b64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("图片 base64 格式非法");
        }
        return decode(bytes);
    }

    public BufferedImage decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("图片数据为空");
        }
        try {
            BufferedImage src = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (src == null) throw new IllegalArgumentException("不支持的图片格式");
            return src;
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("图片解码失败：" + e.getMessage());
        }
    }

    /** 完整预处理链：灰度 → 自动对比度 → Otsu 二值化 → 自动反色 → 缩放 */
    public BufferedImage preprocess(BufferedImage src, double scale, boolean binarize) {
        BufferedImage gray = toGray(src);
        if (binarize) {
            autoContrast(gray);
            int threshold = otsuThreshold(gray);
            binarize(gray, threshold);
            // Tesseract 期望「白底黑字」。深底白字图二值化后会变成黑底白字，
            // 若暗像素占多数说明背景被判黑，需自动反色，否则文字几乎识别不出。
            if (darkRatio(gray) > 0.5) {
                invert(gray);
            }
        }
        if (scale > 1.01) {
            gray = scale(gray, scale);
        }
        return gray;
    }

    /** 统计暗像素（值<128）占比 */
    private double darkRatio(BufferedImage gray) {
        int w = gray.getWidth(), h = gray.getHeight(), dark = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((gray.getRGB(x, y) & 0xFF) < 128) dark++;
            }
        }
        return w == 0 || h == 0 ? 0 : (double) dark / (w * h);
    }

    /** 反色：黑↔白 */
    private void invert(BufferedImage gray) {
        int w = gray.getWidth(), h = gray.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = 255 - (gray.getRGB(x, y) & 0xFF);
                gray.setRGB(x, y, (0xFF000000) | (v << 16) | (v << 8) | v);
            }
        }
    }

    /** 灰度化（加权亮度，符合人眼感知） */
    private BufferedImage toGray(BufferedImage src) {
        BufferedImage gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return gray;
    }

    /** 自动对比度拉伸：把像素直方图拉伸到 0-255，提升低对比度图片可读性 */
    private void autoContrast(BufferedImage gray) {
        int w = gray.getWidth(), h = gray.getHeight();
        int[] hist = new int[256];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                hist[gray.getRGB(x, y) & 0xFF]++;
            }
        }
        // 取 1% 和 99% 分位点，避免极端噪点影响
        int total = w * h, lowCut = (int) (total * 0.01), highCut = total - lowCut;
        int low = 0, high = 255, acc = 0;
        for (int i = 0; i < 256; i++) {
            acc += hist[i];
            if (acc >= lowCut) { low = i; break; }
        }
        acc = 0;
        for (int i = 255; i >= 0; i--) {
            acc += hist[i];
            if (acc >= highCut) { high = i; break; }
        }
        if (high <= low) return;
        double factor = 255.0 / (high - low);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = gray.getRGB(x, y) & 0xFF;
                int nv = (int) ((v - low) * factor);
                nv = Math.max(0, Math.min(255, nv));
                gray.setRGB(x, y, (0xFF000000) | (nv << 16) | (nv << 8) | nv);
            }
        }
    }

    /** Otsu 大类间方差法自动求二值化阈值 */
    private int otsuThreshold(BufferedImage gray) {
        int w = gray.getWidth(), h = gray.getHeight();
        int[] hist = new int[256];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                hist[gray.getRGB(x, y) & 0xFF]++;
            }
        }
        int total = w * h;
        double sum = 0;
        for (int t = 0; t < 256; t++) sum += t * hist[t];
        double sumB = 0, wB = 0, maxVar = 0;
        int threshold = 127;
        for (int t = 0; t < 256; t++) {
            wB += hist[t];
            if (wB == 0) continue;
            double wF = total - wB;
            if (wF == 0) break;
            sumB += t * hist[t];
            double mB = sumB / wB, mF = (sum - sumB) / wF;
            double between = wB * wF * (mB - mF) * (mB - mF);
            if (between > maxVar) { maxVar = between; threshold = t; }
        }
        return threshold;
    }

    /** 按阈值二值化（前景黑、背景白） */
    private void binarize(BufferedImage gray, int threshold) {
        int w = gray.getWidth(), h = gray.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = gray.getRGB(x, y) & 0xFF;
                int nv = v < threshold ? 0 : 255;
                gray.setRGB(x, y, (0xFF000000) | (nv << 16) | (nv << 8) | nv);
            }
        }
    }

    /** 双线性插值缩放 */
    private BufferedImage scale(BufferedImage src, double factor) {
        int nw = Math.max(1, (int) (src.getWidth() * factor));
        int nh = Math.max(1, (int) (src.getHeight() * factor));
        // 限制最大尺寸，避免超大图 OOM（约 1600 万像素）
        long pixels = (long) nw * nh;
        if (pixels > 16_000_000L) {
            double shrink = Math.sqrt(16_000_000.0 / pixels);
            nw = (int) (nw * shrink);
            nh = (int) (nh * shrink);
        }
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    /** 把文本按行拆分，去空行、去首尾空白 */
    public java.util.List<String> splitLines(String text) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (text == null) return lines;
        for (String line : text.split("\\r?\\n")) {
            String t = line.trim();
            if (!t.isEmpty()) lines.add(t);
        }
        return lines;
    }
}
