package com.family.app.allowance;

import java.time.Clock;
import java.time.YearMonth;

import com.family.app.request.FamilyRequest;
import com.family.app.request.RequestHandler;
import com.family.app.request.RequestType;

import org.springframework.stereotype.Component;

/** 승인을 곧 지급으로 보고 승인한 달의 용돈으로 기록한다. */
@Component
class AllowanceRequestHandler implements RequestHandler {

    private final AllowanceEntryRepository entries;
    private final Clock clock;

    AllowanceRequestHandler(AllowanceEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    @Override
    public RequestType supports() {
        return RequestType.ALLOWANCE;
    }

    @Override
    public void onApproved(FamilyRequest request) {
        entries.save(new AllowanceEntry(request.getRequester().getId(), request.getId(),
                YearMonth.now(clock), request.getAllowance().getAmount()));
    }
}
