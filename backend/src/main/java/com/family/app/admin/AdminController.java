package com.family.app.admin;

import java.time.YearMonth;
import java.util.List;

import com.family.app.admin.AdminAuditRepository.AuditView;
import com.family.app.admin.AdminService.FamilySummary;
import com.family.app.admin.AdminService.FamilyView;
import com.family.app.admin.AdminService.LetterBody;
import com.family.app.auth.InvitationService.InvitationView;
import com.family.app.member.MemberService.MemberView;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 승인, 반려, 요청 올리기, 금액 고치기는 일부러 없다. */
@RestController
@RequestMapping("/api/admin")
class AdminController {

    record NameBody(
            @NotBlank(message = "이름을 적어주세요.")
            @Size(max = 30, message = "이름은 30자까지 적을 수 있어요.") String name) {
    }

    private final AdminService service;

    AdminController(AdminService service) {
        this.service = service;
    }

    @GetMapping("/families")
    List<FamilySummary> search(@RequestParam(defaultValue = "") String q) {
        return service.search(q);
    }

    @GetMapping("/families/{id}")
    FamilyView open(@PathVariable Long id, @RequestParam YearMonth month) {
        return service.open(id, month);
    }

    @GetMapping("/letters/{id}")
    LetterBody openLetter(@PathVariable Long id) {
        return service.openLetter(id);
    }

    /** 기록이 빠지지 않게 브라우저에도 남겨두지 않는다. */
    @GetMapping("/photos/{id}/image")
    ResponseEntity<byte[]> openPhoto(@PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore()).body(service.openPhoto(id));
    }

    @PutMapping("/members/{id}/name")
    List<MemberView> rename(@PathVariable Long id, @Valid @RequestBody NameBody body) {
        return service.rename(id, body.name());
    }

    @DeleteMapping("/members/{id}")
    List<MemberView> remove(@PathVariable Long id) {
        return service.remove(id);
    }

    @PostMapping("/members/{id}/invitation")
    InvitationView issueLink(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean replace) {
        return service.issueLink(id, replace);
    }

    @PostMapping("/members/{id}/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void endLogins(@PathVariable Long id) {
        service.endLogins(id);
    }

    @GetMapping("/audit")
    List<AuditView> audits() {
        return service.audits();
    }
}
