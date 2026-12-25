package com.family.app.photo;

import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

@Service
class PhotoService {

    private static final int PAGE_SIZE = 30;

    record PhotoPage(List<PhotoView> photos, boolean hasMore) {
    }

    /** 한 장을 그리는 데 수십 MB가 든다. 한꺼번에 몰리면 결재할 메모리까지 다 쓰므로 두 장씩만 그린다. */
    private final Semaphore drawing = new Semaphore(2);
    private final PhotoWriter writer;
    private final PhotoRepository photos;
    private final PhotoStore store;

    PhotoService(PhotoWriter writer, PhotoRepository photos, PhotoStore store) {
        this.writer = writer;
        this.photos = photos;
        this.store = store;
    }

    /**
     * 같은 키가 이미 있으면 먼저 저장된 사진을 돌려준다. 그림을 다시 그리는 동안 DB 연결을 붙잡지 않게 먼저 그린다.
     * 여기에 트랜잭션을 걸면 제약 위반 뒤 rollback-only가 되어 그 사진을 돌려줄 수 없다.
     */
    PhotoView submit(Member me, PhotoUpload cmd) {
        PhotoImage.Pair images = redraw(cmd.jpeg());
        try {
            return writer.save(me, cmd, images);
        } catch (DataIntegrityViolationException e) {
            Photo existing = photos.findByIdempotencyKey(cmd.idempotencyKey().toString()).orElseThrow(() -> e);
            if (!existing.getUploader().getId().equals(me.getId())) {
                throw new DomainException(Kind.CONFLICT, "사진 올리기를 다시 열고 올려주세요.");
            }
            return get(me, existing.getId());
        }
    }

    private PhotoImage.Pair redraw(byte[] file) {
        try {
            if (!drawing.tryAcquire(10, TimeUnit.SECONDS)) {
                throw new DomainException(Kind.TOO_MANY, "지금 올라오는 사진이 많아요. 잠시 뒤 다시 올려주세요.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        try {
            return PhotoImage.redraw(file);
        } finally {
            drawing.release();
        }
    }

    PhotoPage list(Member me, long before) {
        List<Photo> found = photos.findByFamilyIdAndIdLessThanOrderByIdDesc(me.getFamilyId(), before, Limit.of(PAGE_SIZE + 1));
        return new PhotoPage(found.stream().limit(PAGE_SIZE).map(p -> PhotoView.of(p, me)).toList(), found.size() > PAGE_SIZE);
    }

    PhotoView get(Member me, Long id) {
        return PhotoView.of(visible(me, id), me);
    }

    byte[] image(Member me, Long id, PhotoImage.Size size) {
        return store.find(visible(me, id).getId(), size).orElseThrow(PhotoService::notFound);
    }

    private Photo visible(Member me, Long id) {
        return photos.findWithUploaderById(id).filter(p -> p.isVisibleTo(me)).orElseThrow(PhotoService::notFound);
    }

    static DomainException notFound() {
        return new DomainException(Kind.NOT_FOUND, "사진을 찾을 수 없어요. 지워졌을 수 있어요.");
    }
}
