package com.family.app.admin;

import java.util.List;
import java.util.Optional;

import com.family.app.photo.Photo;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

/** 읽기만 한다. */
interface AdminPhotoRepository extends Repository<Photo, Long> {

    Optional<Photo> findById(Long id);

    @EntityGraph(attributePaths = "uploader")
    List<Photo> findByFamilyIdOrderByIdDesc(Long familyId, Limit limit);
}
