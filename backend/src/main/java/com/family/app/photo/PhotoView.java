package com.family.app.photo;

import java.time.Instant;

import com.family.app.member.Member;

/** @param caption 안 적었으면 빈 글 */
public record PhotoView(Long id, Long uploaderId, String uploaderName, String caption, int width, int height,
        Instant uploadedAt, boolean canDelete) {

    static PhotoView of(Photo p, Member viewer) {
        return new PhotoView(p.getId(), p.getUploader().getId(), p.getUploader().getName(), p.getCaption(),
                p.getWidth(), p.getHeight(), p.getUploadedAt(), p.isDeletableBy(viewer));
    }
}
