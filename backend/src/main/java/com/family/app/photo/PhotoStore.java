package com.family.app.photo;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 그림을 읽고 쓰는 유일한 곳. 부르는 쪽의 트랜잭션에 함께 들어가므로 기록과 그림이 따로 남지 않는다.
 * shortcut: DB에 둔다. 백업이 느려질 만큼 쌓이면 파일 저장소로 옮긴다.
 */
@Component
public class PhotoStore {

    private final JdbcClient jdbc;

    PhotoStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void save(Long photoId, PhotoImage.Size size, PhotoImage image) {
        jdbc.sql("INSERT INTO photo_image (photo_id, size, jpeg) VALUES (?, ?, ?)")
                .params(photoId, size.name(), image.jpeg()).update();
    }

    /** 볼 수 있는 사람인지는 부르는 쪽이 확인한다. */
    Optional<byte[]> find(Long photoId, PhotoImage.Size size) {
        return jdbc.sql("SELECT jpeg FROM photo_image WHERE photo_id = ? AND size = ?")
                .params(photoId, size.name()).query(byte[].class).optional();
    }

    public Optional<byte[]> findFull(Long photoId) {
        return find(photoId, PhotoImage.Size.FULL);
    }
}
