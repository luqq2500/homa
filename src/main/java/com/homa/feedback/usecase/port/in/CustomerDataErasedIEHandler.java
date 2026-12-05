package com.homa.feedback.usecase.port.in;

import com.homa.ie.events.CustomerDataErasedIE;

/** A customer's data was erased: Feedback drops their account and the words of their rating (Compliance). */
public interface CustomerDataErasedIEHandler {

    void handle(CustomerDataErasedIE event);
}
