package com.family.app.letter;

import com.family.app.letter.LetterReader.Box;
import com.family.app.letter.LetterReader.LetterPage;
import com.family.app.letter.LetterReader.Unread;
import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/letters")
class LetterController {

    private final LetterService service;
    private final LetterReader reader;

    LetterController(LetterService service, LetterReader reader) {
        this.service = service;
        this.reader = reader;
    }

    @PostMapping
    LetterView send(@CurrentMember Member me, @Valid @RequestBody LetterSend body) {
        return service.submit(me, body);
    }

    /** before가 없으면 가장 최근 것부터 준다. */
    @GetMapping
    LetterPage list(@CurrentMember Member me, @RequestParam Box box, @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before) {
        return reader.list(me, box, before);
    }

    @GetMapping("/unread")
    Unread unread(@CurrentMember Member me) {
        return reader.unread(me);
    }

    @GetMapping("/{id}")
    LetterView get(@CurrentMember Member me, @PathVariable Long id) {
        return reader.get(me, id);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@CurrentMember Member me, @PathVariable Long id) {
        reader.markRead(me, id);
    }
}
