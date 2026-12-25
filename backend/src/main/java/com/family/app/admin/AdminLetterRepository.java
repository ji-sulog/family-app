package com.family.app.admin;

import java.util.List;
import java.util.Optional;

import com.family.app.letter.Letter;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** 읽기만 한다. LetterRepository를 쓰면 읽음 표시(markRead)까지 딸려 온다. */
interface AdminLetterRepository extends Repository<Letter, Long> {

    Optional<Letter> findById(Long id);

    @Query("select l from Letter l where l.sender.familyId = :familyId order by l.id desc")
    List<Letter> findByFamily(Long familyId, Limit limit);
}
