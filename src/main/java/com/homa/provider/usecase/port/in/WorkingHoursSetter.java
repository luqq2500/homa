package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.SetWorkingHoursRequest;

public interface WorkingHoursSetter {

    void set(SetWorkingHoursRequest request);
}
