package com.family.app.request;

import org.springframework.stereotype.Component;

/** 의제는 승인된 뒤 할 일이 없다. 결정 이력이 곧 결과다. */
@Component
class AgendaRequestHandler implements RequestHandler {

    @Override
    public RequestType supports() {
        return RequestType.AGENDA;
    }

    @Override
    public void onApproved(FamilyRequest request) {
    }
}
