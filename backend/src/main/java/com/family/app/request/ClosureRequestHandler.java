package com.family.app.request;

import com.family.app.member.FamilyClosing;

import org.springframework.stereotype.Component;

/** 살림지기가 모두 승인하면 우리 집을 지울 날을 정한다. */
@Component
class ClosureRequestHandler implements RequestHandler {

    private final FamilyClosing closing;

    ClosureRequestHandler(FamilyClosing closing) {
        this.closing = closing;
    }

    @Override
    public RequestType supports() {
        return RequestType.CLOSURE;
    }

    @Override
    public void onApproved(FamilyRequest request) {
        closing.schedule(request.getRequester().getFamilyId());
    }
}
