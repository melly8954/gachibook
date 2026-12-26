package com.gachibook.image;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.ComponentColorModel;
import java.awt.image.WritableRaster;

/** 사진의 크기 줄이기 (007 research R8) */
final class ImageResizer {

    private ImageResizer() {
    }

    /** 줄인 뒤의 가로·세로. 원본이 더 작으면 그대로다. 만들 때와 주소를 고를 때 어긋나지 않게 이 함수만 쓴다 */
    static Dimension fit(int width, int height, ImageSize size) {
        int longer = Math.max(width, height);
        if (longer <= size.maxSide()) {
            return new Dimension(width, height);
        }
        double ratio = (double) size.maxSide() / longer;
        // 아주 긴 사진의 짧은 변이 0이 되지 않게 함
        return new Dimension(Math.max(1, (int) Math.round(width * ratio)),
                Math.max(1, (int) Math.round(height * ratio)));
    }

    /** 투명한 곳을 흰색으로 채워 줄인 사진 */
    static BufferedImage resize(BufferedImage source, Dimension target) {
        BufferedImage image = grayAsRgb(source);
        // 한 번에 많이 줄이면 건너뛴 픽셀 때문에 무늬가 깨지므로 절반씩 줄임
        do {
            image = draw(image, Math.max(target.width, (image.getWidth() + 1) / 2),
                    Math.max(target.height, (image.getHeight() + 1) / 2));
        } while (image.getWidth() > target.width || image.getHeight() > target.height);
        return image;
    }

    /**
     * 투명도가 있는 흑백 사진을 같은 밝기의 RGB로 읽게 바꾼다. Java2D는 이 형식만 밝기를 다르게 해석해 더 밝게 그린다.
     * 큰 사진의 메모리를 더 쓰지 않게 픽셀은 복사하지 않고 함께 쓴다.
     */
    private static BufferedImage grayAsRgb(BufferedImage source) {
        ColorModel colors = source.getColorModel();
        if (colors.getColorSpace().getType() != ColorSpace.TYPE_GRAY || !colors.hasAlpha()) {
            return source;
        }
        WritableRaster pixels = source.getRaster();
        WritableRaster rgba = pixels.createWritableChild(0, 0, pixels.getWidth(), pixels.getHeight(), 0, 0,
                new int[] {0, 0, 0, 1});
        ColorModel rgb = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), true,
                colors.isAlphaPremultiplied(), Transparency.TRANSLUCENT, colors.getTransferType());
        return new BufferedImage(rgb, rgba, colors.isAlphaPremultiplied(), null);
    }

    private static BufferedImage draw(BufferedImage source, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }
}
