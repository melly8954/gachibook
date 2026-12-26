package com.gachibook.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.WritableRaster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * 올린 사진을 저장할 파일로 바꾸는 처리 (001 research R8)
 *
 * <p>촬영 위치 같은 메타데이터가 손님에게 보이지 않게 픽셀만 남겨 다시 저장한다.
 * 방향 정보도 함께 지워지므로 그 전에 픽셀에 반영한다.
 */
final class ImageProcessor {

    // 눈에 띄는 손상 없이 용량을 줄이는 값. ImageIO의 JPG 기본값은 0.75로 더 낮음
    private static final float QUALITY = 0.9f;
    private static final float RESIZED_QUALITY = 0.85f;
    private static final int UPRIGHT = 1;

    private ImageProcessor() {
    }

    /** @param resized 줄인 JPG. 만들지 않았으면 비어 있다 */
    record ProcessedImage(byte[] content, int width, int height, Map<ImageSize, byte[]> resized) {
    }

    /** @param resize 줄인 사진도 만들지 (007 research R8) */
    static ProcessedImage process(byte[] file, ImageFormat format, boolean resize) {
        BufferedImage image = turnUpright(read(file, format), orientation(file));
        byte[] content = write(image, format, format == ImageFormat.WEBP && isLosslessWebp(file), QUALITY);
        return new ProcessedImage(content, image.getWidth(), image.getHeight(), resize ? resizeAll(image) : Map.of());
    }

    private static Map<ImageSize, byte[]> resizeAll(BufferedImage image) {
        Map<ImageSize, byte[]> resized = new EnumMap<>(ImageSize.class);
        BufferedImage source = image;
        // 큰 것부터 만들어 다음 크기의 원본으로 쓰면 큰 사진을 여러 번 훑지 않음
        for (ImageSize size : List.of(ImageSize.LARGE, ImageSize.SMALL)) {
            source = ImageResizer.resize(source, ImageResizer.fit(image.getWidth(), image.getHeight(), size));
            resized.put(size, write(source, ImageFormat.JPEG, false, RESIZED_QUALITY));
        }
        return resized;
    }

    private static BufferedImage read(byte[] file, ImageFormat format) {
        ImageReader reader = format.openReader(file);
        try {
            return reader.read(0);
        } catch (IOException | RuntimeException e) {
            // 머리글은 맞지만 내용이 깨졌거나 라이브러리가 풀지 못하는 파일 (움직이는 WEBP 등)
            throw new BusinessException(ErrorCode.IMAGE_INVALID_TYPE);
        } finally {
            reader.dispose();
        }
    }

    private static int orientation(byte[] file) {
        try {
            return ImageMetadataReader.readMetadata(new ByteArrayInputStream(file), file.length)
                    .getDirectoriesOfType(ExifIFD0Directory.class).stream()
                    .map(exif -> exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION))
                    .filter(value -> value != null && value >= 1 && value <= 8)
                    .findFirst()
                    .orElse(UPRIGHT);
        } catch (ImageProcessingException | IOException | RuntimeException e) {
            // 사진은 멀쩡하고 메타데이터만 깨진 경우. 어차피 지울 정보라 거절하지 않음
            return UPRIGHT;
        }
    }

    private static BufferedImage turnUpright(BufferedImage source, int orientation) {
        if (orientation == UPRIGHT) {
            return source;
        }
        int right = source.getWidth() - 1;
        int bottom = source.getHeight() - 1;
        // EXIF 방향 5~8은 가로와 세로가 바뀜
        boolean swapped = orientation >= 5;
        int width = swapped ? source.getHeight() : source.getWidth();
        int height = swapped ? source.getWidth() : source.getHeight();

        ColorModel colors = source.getColorModel();
        WritableRaster from = source.getRaster();
        // 투명도와 색 깊이가 바뀌지 않게 원본과 같은 픽셀 구조를 씀
        WritableRaster to = from.createCompatibleWritableRaster(width, height);
        Object pixel = null;
        for (int y = 0; y <= bottom; y++) {
            for (int x = 0; x <= right; x++) {
                pixel = from.getDataElements(x, y, pixel);
                switch (orientation) {
                    case 2 -> to.setDataElements(right - x, y, pixel);
                    case 3 -> to.setDataElements(right - x, bottom - y, pixel);
                    case 4 -> to.setDataElements(x, bottom - y, pixel);
                    case 5 -> to.setDataElements(y, x, pixel);
                    case 6 -> to.setDataElements(bottom - y, x, pixel);
                    case 7 -> to.setDataElements(bottom - y, right - x, pixel);
                    case 8 -> to.setDataElements(y, right - x, pixel);
                    default -> throw new IllegalArgumentException("없는 방향 값: " + orientation);
                }
            }
        }
        return new BufferedImage(colors, to, colors.isAlphaPremultiplied(), null);
    }

    private static byte[] write(BufferedImage image, ImageFormat format, boolean lossless, float quality) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName(format.name()).next();
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(content)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (format != ImageFormat.PNG) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                if (format == ImageFormat.WEBP) {
                    param.setCompressionType(lossless ? "Lossless" : "Lossy");
                }
                param.setCompressionQuality(quality);
            }
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return content.toByteArray();
    }

    /** 무손실 WEBP를 손실로 바꾸지 않기 위한 확인. 무손실이면 픽셀이 VP8L 조각에 들어 있다 */
    private static boolean isLosslessWebp(byte[] file) {
        ByteBuffer buffer = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        // RIFF 머리글(12바이트) 뒤로 이름 4바이트, 길이 4바이트, 내용이 이어짐
        long position = 12;
        while (position + 8 <= file.length) {
            String name = new String(file, (int) position, 4, StandardCharsets.US_ASCII);
            if (name.equals("VP8L")) {
                return true;
            }
            long length = Integer.toUnsignedLong(buffer.getInt((int) position + 4));
            // 길이가 홀수면 1바이트를 채움
            position += 8 + length + (length & 1);
        }
        return false;
    }
}
