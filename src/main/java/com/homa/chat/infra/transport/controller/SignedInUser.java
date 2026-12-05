package com.homa.chat.infra.transport.controller;

/**
 * The person who made the request, as the sign-in token proved: their Google or Apple account, such as GOOGLE:1234. A user
 * is a customer in some chats and a provider in others, so which one they are is decided by the chat.
 */
public record SignedInUser(String account) {}
