package com.archreview.assistant;

import java.util.List;

/** Sends a conversation to a language model and returns its reply. */
public interface ChatModel {
    record Message(String role, String content) {}

    String complete(List<Message> messages);

    /** The model API refused or failed; the message is safe to show to users. */
    class ModelUnavailableException extends RuntimeException {
        private final boolean rateLimited;

        public ModelUnavailableException(String message, boolean rateLimited) {
            super(message);
            this.rateLimited = rateLimited;
        }

        public boolean isRateLimited() {
            return rateLimited;
        }
    }
}
