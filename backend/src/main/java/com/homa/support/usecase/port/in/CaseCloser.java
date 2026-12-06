package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.CaseCloseRequest;
import com.homa.support.usecase.dto.CaseCloseResponse;

/** Support closes a case with a note; both sides are told, and the case can't change (SUP-7). */
public interface CaseCloser {

    CaseCloseResponse close(CaseCloseRequest request);
}
