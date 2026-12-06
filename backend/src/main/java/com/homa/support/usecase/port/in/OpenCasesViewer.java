package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.OpenCasesRequest;
import com.homa.support.usecase.dto.OpenCasesResponse;

/** Open cases, oldest first, each with its type, reservation and how long it has been open (SUP-3). */
public interface OpenCasesViewer {

    OpenCasesResponse view(OpenCasesRequest request);
}
