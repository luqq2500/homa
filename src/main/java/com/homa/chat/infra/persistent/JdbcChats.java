package com.homa.chat.infra.persistent;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.ChatKind;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.Message;
import com.homa.chat.domain.Party;
import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Chats in Postgres, with their messages kept in the order they were sent. The row's version says which change it is
 * built on, so a save made on top of a chat that has changed since fails and the first change recorded wins. Two
 * Enquiries of one customer with one provider cannot both be stored.
 */
public final class JdbcChats implements ChatRepository {

    private record Row(
            String id,
            String kind,
            String customerId,
            String providerId,
            String reservationId,
            Instant readOnlyFrom,
            long version) {}

    private final JdbcClient jdbc;

    public JdbcChats(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Chat> find(ChatId id) {
        return chatsWhere("id = :id", Map.of("id", id.value())).stream().findFirst();
    }

    @Override
    public Optional<Chat> findEnquiry(CustomerId customer, ProviderId provider) {
        return chatsWhere(
                        "kind = 'ENQUIRY' AND customer_id = :customer AND provider_id = :provider",
                        Map.of("customer", customer.value(), "provider", provider.value()))
                .stream()
                .findFirst();
    }

    @Override
    public List<Chat> findOfCustomer(CustomerId customer) {
        return chatsWhere("customer_id = :customer", Map.of("customer", customer.value()));
    }

    @Override
    public List<Chat> findOfProvider(ProviderId provider) {
        return chatsWhere("provider_id = :provider", Map.of("provider", provider.value()));
    }

    @Override
    public List<Chat> findReservationChatsReadOnlyBy(Instant before) {
        return chatsWhere(
                "kind = 'RESERVATION' AND read_only_from <= :before "
                        + "AND EXISTS (SELECT 1 FROM chat_message m WHERE m.chat_id = chat.id)",
                Map.of("before", Rows.utc(before)));
    }

    @Override
    public void save(Chat chat) {
        boolean isNew = chat.version() == 0;
        Rows.requireOneRow(isNew ? insert(chat) : update(chat), "Chat " + chat.id().value());
        int stored = isNew ? 0 : storedMessages(chat);
        List<Message> messages = chat.messages();
        if (stored > messages.size()) {
            jdbc.sql("DELETE FROM chat_message WHERE chat_id = :id AND seq >= :from")
                    .param("id", chat.id().value())
                    .param("from", messages.size())
                    .update();
        }
        for (int seq = stored; seq < messages.size(); seq++) {
            insertMessage(chat, seq, messages.get(seq));
        }
    }

    private int insert(Chat chat) {
        return jdbc.sql("""
                        INSERT INTO chat (id, kind, customer_id, provider_id, reservation_id, read_only_from, version)
                        VALUES (:id, :kind, :customer, :provider, :reservation, :readOnlyFrom, 1)
                        ON CONFLICT DO NOTHING""")
                .param("id", chat.id().value())
                .param("kind", chat.kind().name())
                .param("customer", chat.customer().value())
                .param("provider", chat.provider().value())
                .param("reservation", chat.reservationId().orElse(null))
                .param("readOnlyFrom", Rows.utc(chat.readOnlyFrom().orElse(null)))
                .update();
    }

    private int update(Chat chat) {
        return jdbc.sql("""
                        UPDATE chat SET read_only_from = :readOnlyFrom, version = version + 1
                        WHERE id = :id AND version = :version""")
                .param("id", chat.id().value())
                .param("readOnlyFrom", Rows.utc(chat.readOnlyFrom().orElse(null)))
                .param("version", chat.version())
                .update();
    }

    private int storedMessages(Chat chat) {
        return jdbc.sql("SELECT count(*) FROM chat_message WHERE chat_id = :id")
                .param("id", chat.id().value())
                .query(Integer.class)
                .single();
    }

    private void insertMessage(Chat chat, int seq, Message message) {
        jdbc.sql("""
                        INSERT INTO chat_message (chat_id, seq, author, text, photo, sent_at)
                        VALUES (:chat, :seq, :author, :text, :photo, :sentAt)""")
                .param("chat", chat.id().value())
                .param("seq", seq)
                .param("author", message.author().name())
                .param("text", message.text())
                .param("photo", message.photo().orElse(null))
                .param("sentAt", Rows.utc(message.sentAt()))
                .update();
    }

    private List<Chat> chatsWhere(String condition, Map<String, Object> params) {
        List<Row> rows = jdbc.sql("SELECT * FROM chat WHERE " + condition + " ORDER BY id")
                .params(params)
                .query((rs, i) -> row(rs))
                .list();
        Map<String, List<Message>> messages = messagesOf(rows);
        return rows.stream()
                .map(row -> Chat.restore(
                        new ChatId(row.id()),
                        ChatKind.valueOf(row.kind()),
                        new CustomerId(row.customerId()),
                        new ProviderId(row.providerId()),
                        row.reservationId(),
                        row.readOnlyFrom(),
                        messages.getOrDefault(row.id(), List.of()),
                        row.version()))
                .toList();
    }

    private Map<String, List<Message>> messagesOf(List<Row> rows) {
        Map<String, List<Message>> byChat = new HashMap<>();
        if (rows.isEmpty()) {
            return byChat;
        }
        jdbc.sql("SELECT * FROM chat_message WHERE chat_id IN (:ids) ORDER BY chat_id, seq")
                .param("ids", rows.stream().map(Row::id).toList())
                .query((rs, i) -> {
                    byChat.computeIfAbsent(rs.getString("chat_id"), key -> new ArrayList<>()).add(message(rs));
                    return null;
                })
                .list();
        return byChat;
    }

    private static Row row(ResultSet rs) throws SQLException {
        return new Row(
                rs.getString("id"),
                rs.getString("kind"),
                rs.getString("customer_id"),
                rs.getString("provider_id"),
                rs.getString("reservation_id"),
                Rows.instant(rs, "read_only_from"),
                rs.getLong("version"));
    }

    private static Message message(ResultSet rs) throws SQLException {
        return new Message(
                Party.valueOf(rs.getString("author")),
                rs.getString("text"),
                Optional.ofNullable(rs.getString("photo")),
                Rows.instant(rs, "sent_at"));
    }
}
