package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.AccountDeletionRequest;
import com.homa.customer.usecase.dto.AccountDeletionResponse;

/** The customer deletes their account in the app: their reservations that haven't ended are withdrawn or cancelled first (CUS-7). */
public interface MyAccountDeleter {

    AccountDeletionResponse delete(AccountDeletionRequest request);
}
