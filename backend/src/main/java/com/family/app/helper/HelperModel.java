package com.family.app.helper;

import java.util.List;

/** 도우미가 쓰는 AI. 구현이 빈으로 없으면 도우미는 꺼진다. 기다리다 그만두면 부르던 스레드에 인터럽트를 건다. */
interface HelperModel {

    /** 글마다 뜻을 나타내는 숫자들. 길이가 1로 맞춰져 있어서 두 글의 숫자를 곱해 더하면 뜻이 가까운 정도가 된다. */
    List<float[]> embed(List<String> texts) throws Exception;

    /** 실험실. 지침과 찾은 항목을 읽고 답을 쓴다. */
    String write(String guide, String question) throws Exception;
}
