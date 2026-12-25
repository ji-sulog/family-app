package com.family.app.admin;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** 비밀번호를 물어보고 환경 변수에 넣을 해시를 알려준다. 서버가 쓰는 코드가 아니라 README에 적은 명령으로 따로 실행한다. */
class AdminPasswordHash {

    public static void main(String[] args) {
        var console = System.console();
        String password = console != null
                ? new String(console.readPassword("관리자 비밀번호 (16자 이상): "))
                : new Scanner(System.in).nextLine();
        if (password.length() < 16 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            System.err.println("16자 이상, 72바이트 이하로 정해주세요.");
            System.exit(1);
        }
        System.out.println(new BCryptPasswordEncoder().encode(password));
    }
}
