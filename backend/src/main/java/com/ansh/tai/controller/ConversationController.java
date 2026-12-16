package com.ansh.tai.controller;

import com.ansh.tai.domain.SendMessageRequest;
import com.ansh.tai.domain.SendMessageResponse;
import com.ansh.tai.domain.TitleRequest;
import com.ansh.tai.domain.dto.ConversationDto;
import com.ansh.tai.domain.dto.MessageDto;
import com.ansh.tai.domain.entity.ChatMessage;
import com.ansh.tai.domain.entity.Conversation;
import com.ansh.tai.mapper.ChatMapper;
import com.ansh.tai.service.ChatService;
import com.ansh.tai.service.ConversationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "api/v1")
public class ConversationController {
    private final ConversationService serve;
    private final ChatService chat;
    private final ChatMapper map;

    public ConversationController(ConversationService conversations, ChatService chat, ChatMapper map) {
        this.serve = conversations;
        this.chat = chat;
        this.map = map;
    }

    @GetMapping("/courses/{courseId}/conversations")
    public ResponseEntity<List<ConversationDto>> listConversation(@PathVariable UUID courseId) {
        List<Conversation> convs = serve.listConversations(courseId);
        List<ConversationDto> convsDto = convs.stream().map(map::toDto).toList();
        return ResponseEntity.ok(convsDto);
    }

    @PostMapping("/courses/{courseId}/conversations")
    public ResponseEntity<ConversationDto> createConversation(
            @PathVariable UUID courseId, @RequestBody TitleRequest req) {
        Conversation conv = serve.createConversation(courseId, req.title());
        return new ResponseEntity<>(map.toDto(conv), HttpStatus.CREATED);
    }

    @PatchMapping("/conversations/{id}")
    public ResponseEntity<ConversationDto> renameConversation(
            @PathVariable UUID id, @RequestBody TitleRequest req) {
        Conversation conv = serve.renameConversation(id, req.title());
        return ResponseEntity.ok(map.toDto(conv));
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> deleteConversation(@PathVariable UUID id) {
        serve.deleteConversation(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @GetMapping("/conversations/{id}/messages")
    public ResponseEntity<List<MessageDto>> listMessages(@PathVariable UUID id) {
        List<ChatMessage> messes = chat.listMessages(id);
        List<MessageDto> messDto = messes.stream().map(map::toDto).toList();
        return ResponseEntity.ok(messDto);
    }

    @PostMapping("/conversations/{id}/messages")
    public ResponseEntity<SendMessageResponse> sendMessage(
            @PathVariable UUID id, @RequestBody SendMessageRequest req) {
        if (req.content() == null || req.content().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message can't be empty");
        }
        ChatMessage[] pair = chat.send(id, req.content().strip(), req.documentId(), req.pageNumber());
        return ResponseEntity.ok(new SendMessageResponse(map.toDto(pair[0]), map.toDto(pair[1])));
    }
}
