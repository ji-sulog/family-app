package com.family.app.request;

/** 승인된 뒤 할 일. 요청 종류마다 구현체를 하나씩 둔다. */
public interface RequestHandler {

    RequestType supports();

    void onApproved(FamilyRequest request);
}
