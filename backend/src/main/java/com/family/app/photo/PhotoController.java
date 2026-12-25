package com.family.app.photo;

import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/photos")
class PhotoController {

    private final PhotoService service;
    private final PhotoWriter writer;

    PhotoController(PhotoService service, PhotoWriter writer) {
        this.service = service;
        this.writer = writer;
    }

    @PostMapping
    PhotoView upload(@CurrentMember Member me, @Valid @RequestBody PhotoUpload body) {
        return service.submit(me, body);
    }

    /** before가 없으면 가장 최근 것부터 준다. */
    @GetMapping
    PhotoService.PhotoPage list(@CurrentMember Member me, @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before) {
        return service.list(me, before);
    }

    @GetMapping("/{id}")
    PhotoView get(@CurrentMember Member me, @PathVariable Long id) {
        return service.get(me, id);
    }

    /** 저장해두되 쓸 때마다 물어보게 한다. 로그아웃하거나 지운 뒤에 저장된 그림이 보이지 않는다. */
    @GetMapping("/{id}/image")
    ResponseEntity<byte[]> image(@CurrentMember Member me, @PathVariable Long id, @RequestParam PhotoImage.Size size) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(id + "-" + size).body(service.image(me, id, size));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@CurrentMember Member me, @PathVariable Long id) {
        writer.remove(me, id);
    }
}
