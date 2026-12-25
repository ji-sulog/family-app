package com.family.app.photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * 서버가 다시 그린 JPEG. 받은 파일에서 픽셀만 옮기므로 찍은 곳의 좌표나 기기 이름이 남지 않고,
 * 그림인 척하는 다른 파일은 여기서 걸린다.
 */
record PhotoImage(int width, int height, byte[] jpeg) {

    enum Size { FULL, THUMB }

    /** 앱은 1,600 × 1,600만큼으로 줄여 보낸다. 세로로 긴 캡처가 있어서 한 변이 아니라 넓이로 본다. */
    private static final long MAX_PIXELS = 2048 * 2048;
    /** 네모난 칸에 채워 보여주므로 짧은 쪽을 맞춘다. */
    private static final int THUMB_SHORT_SIDE = 360;
    private static final float QUALITY = 0.85f;

    record Pair(PhotoImage full, PhotoImage thumb) {
    }

    static Pair redraw(byte[] file) {
        BufferedImage pixels;
        try {
            pixels = read(file);
        } catch (IOException | RuntimeException e) {
            if (e instanceof DomainException tooBig) {
                throw tooBig;
            }
            throw new DomainException(Kind.INVALID, "사진으로 읽을 수 없는 파일이에요. 다른 사진을 골라주세요.");
        }
        return new Pair(draw(pixels, 1),
                draw(pixels, Math.min(1, (double) THUMB_SHORT_SIDE / Math.min(pixels.getWidth(), pixels.getHeight()))));
    }

    /** 파일은 작아도 펼치면 수 GB가 되는 그림이 있어서, 펼치기 전에 크기부터 본다. */
    private static BufferedImage read(byte[] file) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
        try (var in = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            reader.setInput(in, true, true);
            if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                throw new DomainException(Kind.INVALID, "사진이 너무 커요. 앱을 새로 열고 다시 올려주세요.");
            }
            // 같은 그림을 겹쳐 그리는 횟수. 정상 사진은 열 번쯤이고, 묶지 않으면 수십 KB짜리 파일이 몇 분을 붙잡는다
            ImageReadParam param = reader.getDefaultReadParam();
            param.setSourceProgressivePasses(0, 20);
            return reader.read(0, param);
        } finally {
            reader.dispose();
        }
    }

    private static PhotoImage draw(BufferedImage pixels, double scale) {
        int width = Math.max(1, (int) Math.round(pixels.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(pixels.getHeight() * scale));
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D pen = canvas.createGraphics();
        Image from = scale == 1 ? pixels : pixels.getScaledInstance(width, height, Image.SCALE_SMOOTH);
        pen.drawImage(from, 0, 0, Color.WHITE, null);
        pen.dispose();
        return new PhotoImage(width, height, write(canvas));
    }

    private static byte[] write(BufferedImage canvas) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var out = new MemoryCacheImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            writer.setOutput(out);
            writer.write(null, new IIOImage(canvas, null, null), param);
        } catch (IOException e) {
            throw new IllegalStateException("메모리에 그리다 실패했다", e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
