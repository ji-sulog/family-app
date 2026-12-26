package com.family.app.request;

import com.family.app.member.Visibility;

import org.springframework.stereotype.Component;

/** 올린 구성원을 전체 공개로 바꾼다. */
@Component
class VisibilityRequestHandler implements RequestHandler {

    @Override
    public RequestType supports() {
        return RequestType.VISIBILITY;
    }

    @Override
    public void onApproved(FamilyRequest request) {
        request.getRequester().changeVisibility(Visibility.FULL);
    }
}
