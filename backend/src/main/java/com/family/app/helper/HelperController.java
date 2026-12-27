package com.family.app.helper;

import com.family.app.helper.HelperService.Found;
import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/helper")
class HelperController {

    /** @param lab AI가 답을 쓰는 실험실이 켜져 있는지 */
    record StateView(boolean on, boolean lab) {
    }

    record QuestionBody(@NotBlank(message = "무엇이 궁금한지 적어주세요.")
            @Size(max = 500, message = "질문은 500자까지 적을 수 있어요.") String question) {
    }

    record AnswerView(String answer) {
    }

    private final HelperService service;

    HelperController(HelperService service) {
        this.service = service;
    }

    @GetMapping
    StateView state(@CurrentMember Member me) {
        return new StateView(service.isOn(), service.hasLab());
    }

    /** 설명서에서 찾은 항목을 그대로 준다. 질문이 주소에 남지 않게 POST로 받는다. */
    @PostMapping("/search")
    Found search(@CurrentMember Member me, @Valid @RequestBody QuestionBody body) {
        return service.find(body.question());
    }

    /** 실험실 */
    @PostMapping("/answers")
    AnswerView answer(@CurrentMember Member me, @Valid @RequestBody QuestionBody body) {
        return new AnswerView(service.write(me, body.question()));
    }
}
