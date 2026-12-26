package com.family.app.photo;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.family.app.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

class PhotoTest extends IntegrationTest {

    private static final String SECRET_PLACE = "GPS 37.5665,126.9780";

    @Test
    void 가족_모두가_보고_다른_가족은_어떤_길로도_볼_수_없다() throws Exception {
        long id = upload(SEOYEON, "바다에서");

        for (long member : List.of(MOM, MINJUN, SEOYEON)) {
            assertThat(get(member, "/api/photos")).bodyJson().extractingPath("$.photos[0].caption").isEqualTo("바다에서");
            assertThat(get(member, "/api/photos/" + id)).bodyJson().extractingPath("$.uploaderName").isEqualTo("서연");
            assertThat(image(member, id, "THUMB")).hasStatusOk().hasHeader("Content-Type", "image/jpeg");
        }
        assertThat(get(NEIGHBOR, "/api/photos")).bodyJson().extractingPath("$.photos").asArray().isEmpty();
        assertThat(get(NEIGHBOR, "/api/photos/" + id)).hasStatus(404);
        assertThat(image(NEIGHBOR, id, "FULL")).hasStatus(404);
        assertThat(delete(NEIGHBOR, id)).hasStatus(404);
        assertThat(mvc.get().uri("/api/photos/" + id + "/image?size=FULL")).hasStatus(401);
    }

    @Test
    void 위치_정보가_든_사진을_올려도_저장된_그림에는_남지_않는다() throws Exception {
        byte[] taken = withExif(jpeg(1200, 900));
        assertThat(text(taken)).contains(SECRET_PLACE);
        long id = id(upload(MOM, UUID.randomUUID(), "", taken));

        assertThat(get(MOM, "/api/photos/" + id)).bodyJson().extractingPath("$.width").isEqualTo(1200);
        for (String size : List.of("FULL", "THUMB")) {
            byte[] kept = image(MOM, id, size).getResponse().getContentAsByteArray();
            assertThat(text(kept)).doesNotContain(SECRET_PLACE).doesNotContain("Exif");
        }
        BufferedImage thumb = ImageIO.read(new ByteArrayInputStream(image(MOM, id, "THUMB").getResponse().getContentAsByteArray()));
        assertThat(List.of(thumb.getWidth(), thumb.getHeight())).containsExactly(480, 360);
    }

    @Test
    void 세로로_긴_캡처도_글씨를_읽을_수_있게_남는다() throws Exception {
        long id = id(upload(MOM, UUID.randomUUID(), "", jpeg(588, 4354)));
        assertThat(get(MOM, "/api/photos/" + id)).bodyJson().extractingPath("$.height").isEqualTo(4354);
        BufferedImage thumb = ImageIO.read(new ByteArrayInputStream(image(MOM, id, "THUMB").getResponse().getContentAsByteArray()));
        assertThat(thumb.getWidth()).isEqualTo(360);
    }

    @Test
    void 그림이_아니거나_너무_크면_저장하지_않는다() throws Exception {
        byte[] whole = jpeg(400, 300);
        List<byte[]> bad = List.of("<html>안녕</html>".getBytes(StandardCharsets.UTF_8), new byte[] {1}, Arrays.copyOf(whole, 100),
                png(), jpeg(2049, 2048), pretendingToBe(60_000, whole));
        for (byte[] file : bad) {
            assertThat(upload(MOM, UUID.randomUUID(), "", file)).hasStatus(400);
        }
        assertThat(post(MOM, "/api/photos", "{\"idempotencyKey\":\"%s\"}".formatted(UUID.randomUUID()))).hasStatus(400);
        assertThat(upload(MOM, UUID.randomUUID(), "가".repeat(201), whole)).hasStatus(400);
        assertThat(count("photo")).isZero();
        assertThat(count("photo_image")).isZero();
    }

    /** 같은 자리를 겹쳐 그리라는 명령은 16바이트면 하나 더 적을 수 있다. 다 따르면 41KB짜리 파일에 20초가 넘게 걸린다. */
    @Test
    void 겹쳐_그리기를_천_번_적은_파일도_금방_끝난다() throws Exception {
        byte[] file = repeatLastScan(progressive(2048, 2048), 1000);
        long start = System.nanoTime();
        assertThat(upload(MOM, UUID.randomUUID(), "", file)).hasStatusOk();
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(8));
    }

    @Test
    void 같은_키로_동시에_두_번_올려도_한_장이고_둘_다_같은_사진을_받는다() throws Exception {
        UUID key = UUID.randomUUID();
        byte[] file = jpeg(400, 300);

        var results = together(() -> upload(MOM, key, "한 번", file), () -> upload(MOM, key, "한 번", file));

        assertThat(id(results.get(0).get())).isEqualTo(id(results.get(1).get()));
        assertThat(count("photo")).isEqualTo(1);
        assertThat(count("photo_image")).isEqualTo(2);
        assertThat(upload(DAD, key, "", file)).hasStatus(409);
    }

    @Test
    void 올린_사람과_살림지기만_지울_수_있고_지우면_그림도_남지_않는다() throws Exception {
        long moms = upload(MOM, "");
        long minjuns = upload(MINJUN, "");
        assertThat(delete(MINJUN, moms)).hasStatus(403);
        assertThat(delete(SEOYEON, minjuns)).hasStatus(403);
        assertThat(get(SEOYEON, "/api/photos/" + minjuns)).bodyJson().extractingPath("$.canDelete").isEqualTo(false);
        assertThat(get(MINJUN, "/api/photos/" + minjuns)).bodyJson().extractingPath("$.canDelete").isEqualTo(true);

        assertThat(delete(MINJUN, minjuns)).hasStatus(204);
        assertThat(delete(DAD, moms)).hasStatus(204);
        assertThat(image(MOM, moms, "FULL")).hasStatus(404);
        assertThat(count("photo_image")).isZero();
    }

    @Test
    void 저장해둔_그림도_쓸_때마다_볼_수_있는_사람인지_확인한다() throws Exception {
        long id = upload(MOM, "");
        MvcTestResult first = image(MOM, id, "FULL");
        assertThat(first).hasHeader("Cache-Control", "no-cache, private").hasHeader("ETag", "\"" + id + "-FULL\"");

        delete(MOM, id);
        assertThat(image(MOM, id, "FULL")).hasStatus(404);
    }

    @Test
    void 목록은_서른_장씩_최근_것부터_주고_한_집이_천_장을_넘지_못한다() throws Exception {
        jdbc.update("""
                INSERT INTO photo (family_id, uploader_id, caption, width, height, idempotency_key, uploaded_at)
                SELECT 1, 1, g::text, 1, 1, gen_random_uuid(), now() FROM generate_series(1, 999) g
                """);
        MvcTestResult page = get(MOM, "/api/photos");
        assertThat(page).bodyJson().extractingPath("$.photos[*].caption").asArray().hasSize(30).startsWith("999").endsWith("970");
        int last = JsonPath.read(page.getResponse().getContentAsString(), "$.photos[29].id");
        assertThat(get(MOM, "/api/photos?before=" + last)).bodyJson().extractingPath("$.photos[0].caption").isEqualTo("969");

        upload(MOM, "");
        assertThat(upload(MOM, UUID.randomUUID(), "", jpeg(40, 30))).hasStatus(409);
        assertThat(count("photo")).isEqualTo(1000);
    }

    private long upload(long memberId, String caption) throws Exception {
        return id(upload(memberId, UUID.randomUUID(), caption, jpeg(400, 300)));
    }

    private MvcTestResult upload(long memberId, UUID key, String caption, byte[] file) {
        return post(memberId, "/api/photos", "{\"idempotencyKey\":\"%s\",\"caption\":\"%s\",\"jpeg\":\"%s\"}"
                .formatted(key, caption, Base64.getEncoder().encodeToString(file)));
    }

    private static long id(MvcTestResult uploaded) throws Exception {
        assertThat(uploaded).hasStatusOk();
        return ((Number) JsonPath.read(uploaded.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private MvcTestResult delete(long memberId, long id) {
        return delete(memberId, "/api/photos/" + id);
    }

    private MvcTestResult image(long memberId, long id, String size) {
        return get(memberId, "/api/photos/" + id + "/image?size=" + size);
    }

    private static String text(byte[] file) {
        return new String(file, StandardCharsets.ISO_8859_1);
    }

    private static byte[] jpeg(int width, int height) throws IOException {
        return encode(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpeg");
    }

    private static byte[] progressive(int width, int height) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var bytes = new ByteArrayOutputStream();
        try (var out = ImageIO.createImageOutputStream(bytes)) {
            var param = writer.getDefaultWriteParam();
            param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
            writer.setOutput(out);
            writer.write(null, new IIOImage(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), null, null), param);
        }
        writer.dispose();
        return bytes.toByteArray();
    }

    /** 마지막 스캔(SOS부터 EOI 앞까지)을 여러 번 이어 붙인다. */
    private static byte[] repeatLastScan(byte[] jpeg, int times) {
        int end = jpeg.length - 2, scan = end;
        while ((jpeg[scan] & 0xFF) != 0xFF || (jpeg[scan + 1] & 0xFF) != 0xDA) {
            scan--;
        }
        var out = new ByteArrayOutputStream();
        out.write(jpeg, 0, end);
        for (int i = 0; i < times; i++) {
            out.write(jpeg, scan, end - scan);
        }
        out.write(jpeg, end, 2);
        return out.toByteArray();
    }

    private static byte[] png() throws IOException {
        return encode(new BufferedImage(40, 30, BufferedImage.TYPE_INT_ARGB), "png");
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, bytes)).isTrue();
        return bytes.toByteArray();
    }

    /** 폰이 넣는 것처럼 JPEG의 맨 앞(SOI 다음)에 APP1 조각을 끼운다. */
    private static byte[] withExif(byte[] jpeg) {
        byte[] exif = ("Exif\0\0" + SECRET_PLACE).getBytes(StandardCharsets.ISO_8859_1);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.writeBytes(new byte[] {(byte) 0xFF, (byte) 0xE1, 0, (byte) (exif.length + 2)});
        out.writeBytes(exif);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    /** 파일은 작은데 가로세로를 크게 적은 그림. 펼치려고 하면 메모리가 바닥난다. */
    private static byte[] pretendingToBe(int side, byte[] jpeg) {
        byte[] fake = jpeg.clone();
        for (int i = 0; i < fake.length - 8; i++) {
            if ((fake[i] & 0xFF) == 0xFF && (fake[i + 1] & 0xFF) == 0xC0) {
                fake[i + 5] = fake[i + 7] = (byte) (side >> 8);
                fake[i + 6] = fake[i + 8] = (byte) side;
                return fake;
            }
        }
        throw new IllegalStateException("크기가 적힌 곳을 찾지 못했다");
    }
}
