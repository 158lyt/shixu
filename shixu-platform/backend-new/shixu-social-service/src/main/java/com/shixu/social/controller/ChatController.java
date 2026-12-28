package com.shixu.social.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.social.dto.ChatMessageVO;
import com.shixu.social.dto.ChatSendRequest;
import com.shixu.social.dto.ChatSessionRequest;
import com.shixu.social.dto.ChatSessionVO;
import com.shixu.social.service.ChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 聊天接口（接口清单第六节 1–5） */
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/session")
    public Result<ChatSessionVO> openSession(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                             @RequestBody ChatSessionRequest req) {
        return Result.ok(chatService.openSession(req, cu));
    }

    @GetMapping("/session/{sessionId}")
    public Result<ChatSessionVO> getSession(@PathVariable String sessionId,
                                            @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(chatService.getSession(sessionId, cu));
    }

    @GetMapping("/sessions")
    public Result<List<ChatSessionVO>> sessions(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(chatService.sessions(cu));
    }

    @GetMapping("/messages")
    public Result<PageResult<ChatMessageVO>> messages(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                      @RequestParam("sessionId") String sessionId,
                                                      @RequestParam(required = false) Integer page,
                                                      @RequestParam(required = false) Integer size) {
        return Result.ok(chatService.messages(sessionId, page, size, cu));
    }

    @PostMapping("/messages")
    public Result<ChatMessageVO> send(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                      @RequestBody ChatSendRequest req) {
        return Result.ok(chatService.send(req, cu));
    }
}
