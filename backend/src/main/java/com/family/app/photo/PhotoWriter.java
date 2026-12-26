package com.family.app.photo;

import java.time.Clock;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 저장과 지우기만 맡는다. 제약 위반으로 롤백돼도 호출한 쪽(PhotoService)은 이어서 조회할 수 있다. */
@Component
class PhotoWriter {

    /** 누구나 가족을 만들 수 있으므로 한 집이 저장 공간을 다 쓰지 못하게 한다. */
    static final int MAX_PER_FAMILY = 1000;

    private final PhotoRepository photos;
    private final PhotoStore store;
    private final MemberRepository members;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    PhotoWriter(PhotoRepository photos, PhotoStore store, MemberRepository members, ApplicationEventPublisher events, Clock clock) {
        this.photos = photos;
        this.store = store;
        this.members = members;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    PhotoView save(Member uploader, PhotoUpload cmd, PhotoImage.Pair images) {
        Photo photo = photos.saveAndFlush(new Photo(uploader, cmd.caption(), images.full(), cmd.idempotencyKey(), clock.instant()));
        if (photos.countByFamilyId(uploader.getFamilyId()) > MAX_PER_FAMILY) {
            throw new DomainException(Kind.CONFLICT, "사진이 1,000장이라 더 올릴 수 없어요. 오래된 사진을 지우고 올려주세요.");
        }
        store.save(photo.getId(), PhotoImage.Size.FULL, images.full());
        store.save(photo.getId(), PhotoImage.Size.THUMB, images.thumb());
        events.publishEvent(new Notice(members.findByFamilyIdAndLeftAtIsNullOrderById(uploader.getFamilyId()).stream()
                .map(Member::getId).filter(id -> !id.equals(uploader.getId())).toList(), uploader.getName() + ": 사진을 올렸어요", "/photos"));
        return PhotoView.of(photo, uploader);
    }

    @Transactional
    void remove(Member me, Long id) {
        Photo photo = photos.findById(id).filter(p -> p.isVisibleTo(me)).orElseThrow(PhotoService::notFound);
        if (!photo.isDeletableBy(me)) {
            throw new DomainException(Kind.FORBIDDEN, "올린 사람과 살림지기만 지울 수 있어요.");
        }
        photos.remove(id);
    }
}
