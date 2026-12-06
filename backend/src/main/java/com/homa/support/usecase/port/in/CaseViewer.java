package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.CaseViewRequest;
import com.homa.support.usecase.dto.CaseViewResponse;

/** A case with its reservation, both sides' details, completion media, any report and the money outcome (SUP-4, RES-22). The chat is read in Chat (CHAT-4). */
public interface CaseViewer {

    CaseViewResponse view(CaseViewRequest request);
}
