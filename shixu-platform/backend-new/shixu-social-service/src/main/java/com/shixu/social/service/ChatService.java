package com.shixu.social.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.UserBrief;
import com.shixu.social.dto.ChatMessageVO;
import com.shixu.social.dto.ChatSendRequest;
import com.shixu.social.dto.ChatSessionRequest;
import com.shixu.social.dto.ChatSessionVO;
import com.shixu.social.entity.Appoint;
import com.shixu.social.entity.ChatRecord;
import com.shixu.social.feign.RemoteServices;
import com.shixu.social.support.Util;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 站内一对一聊天：
 *  - sessionId = 两个 userId 字典序排序后用 _ 拼接（正好 49 位）；路由 /chat/:id 的 id 就是 sessionId
 *  - 第 0 页是最新一页，每页内按时间从旧到新排；拉取时把发给自己的未读消息置为已读
 *  - 发送支持 { sessionId, content, msgType? } 与 { receiverId, content, msgType?, goodsId? } 两种写法
 */
@Service
public class ChatService {

    private final MongoTemplate mongo;
    private final RemoteServices remote;

    public ChatService(MongoTemplate mongo, RemoteServices remote) {
        this.mongo = mongo;
        this.remote = remote;
    }

    // ------------------------------------------------------------ 会话

    /** 详情页“联系卖家”：建立或复用会话，返回 ChatSessionVO，不自动发消息 */
    public ChatSessionVO openSession(ChatSessionRequest req, CurrentUser cu) {
        cu.requireNotAdmin();
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String peerId;
        String goodsId = null;
        String goodsTitle = null;
        if (Util.hasText(req.getGoodsId())) {
            GoodsBrief g = remote.goods(req.getGoodsId().trim());
            if (g == null) {
                throw BizException.notFound("物品不存在");
            }
            goodsId = g.getId();
            goodsTitle = g.getTitle();
            peerId = g.getUserId();
        } else if (Util.hasText(req.getPeerId()) && ObjectId.isValid(req.getPeerId().trim())) {
            peerId = req.getPeerId().trim();
        } else {
            throw BizException.badRequest("请指定 goodsId 或 peerId");
        }
        if (peerId.equals(cu.getId())) {
            throw BizException.badRequest("不能与自己聊天");
        }
        return buildSession(cu.getId(), peerId, goodsId, goodsTitle);
    }

    /** 聊天页进入时获取会话信息 */
    public ChatSessionVO getSession(String sessionId, CurrentUser cu) {
        cu.requireNotAdmin();
        String[] ids = Util.parseSessionId(sessionId);
        if (ids == null) {
            throw BizException.notFound("会话不存在");
        }
        requireParticipant(ids, cu);
        String peerId = cu.getId().equals(ids[0]) ? ids[1] : ids[0];
        return buildSession(cu.getId(), peerId, null, null);
    }

    /** 我的会话列表数组：ChatSessionVO + lastContent、lastTime、unreadCount */
    public List<ChatSessionVO> sessions(CurrentUser cu) {
        cu.requireNotAdmin();
        ObjectId me = new ObjectId(cu.getId());
        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("participants").is(me)),
                Aggregation.sort(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))),
                Aggregation.group("sessionId")
                        .first("content").as("lastContent")
                        .first("createdAt").as("lastTime")
                        .first("senderId").as("lastSenderId")
        );
        List<Document> docs = mongo.aggregate(agg, "chat_record", Document.class).getMappedResults();
        List<ChatSessionVO> out = new ArrayList<>();
        for (Document d : docs) {
            String sid = d.getString("_id");
            String[] ids = Util.parseSessionId(sid);
            if (ids == null) {
                continue;
            }
            String peerId = cu.getId().equals(ids[0]) ? ids[1] : ids[0];
            ChatSessionVO v;
            try {
                v = buildSession(cu.getId(), peerId, null, null);
            } catch (BizException e) {
                // 对方账号信息取不到时仍然返回会话，避免整个列表失败
                v = new ChatSessionVO();
                v.setSessionId(sid);
                v.setSellerId(peerId);
            }
            v.setLastContent(d.getString("lastContent"));
            Object lt = d.get("lastTime");
            if (lt instanceof Date date) {
                v.setLastTime(LocalDateTime.ofInstant(date.toInstant(), DateTimeUtil.ZONE));
            } else if (lt instanceof LocalDateTime ldt) {
                v.setLastTime(ldt);
            }
            long unread = mongo.count(Query.query(Criteria.where("sessionId").is(sid)
                    .and("receiverId").is(me).and("read").is(false)), ChatRecord.class, "chat_record");
            v.setUnreadCount(unread);
            out.add(v);
        }
        return out;
    }

    // ------------------------------------------------------------ 消息

    /** 分页拉取消息：第 0 页是最新一页，每页内按时间从旧到新；拉取时把发给自己的未读消息置为已读 */
    public PageResult<ChatMessageVO> messages(String sessionId, Integer page, Integer size, CurrentUser cu) {
        cu.requireNotAdmin();
        String[] ids = Util.parseSessionId(sessionId);
        if (ids == null) {
            throw BizException.notFound("会话不存在");
        }
        requireParticipant(ids, cu);
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        ObjectId me = new ObjectId(cu.getId());
        // 先把发给自己的未读消息置为已读
        mongo.updateMulti(Query.query(Criteria.where("sessionId").is(sessionId)
                        .and("receiverId").is(me).and("read").is(false)),
                new Update().set("read", true), "chat_record");
        Criteria c = Criteria.where("sessionId").is(sessionId);
        long total = mongo.count(Query.query(c), ChatRecord.class, "chat_record");
        long skip = Math.max(0, total - (long) (p + 1) * s);
        List<ChatRecord> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("_id")))
                .skip((int) skip).limit(s), ChatRecord.class, "chat_record");
        List<ChatMessageVO> out = new ArrayList<>();
        for (ChatRecord r : list) {
            out.add(toMessageVO(r));
        }
        return PageResult.of(out, total, p, s);
    }

    /** 发送消息 */
    public ChatMessageVO send(ChatSendRequest req, CurrentUser cu) {
        cu.requireNotAdmin();
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String content = req.getContent() == null ? "" : req.getContent().trim();
        if (content.isEmpty() || content.length() > 1000) {
            throw BizException.badRequest("消息内容需为 1–1000 字");
        }
        String msgType = Util.hasText(req.getMsgType()) ? req.getMsgType().trim().toUpperCase() : "TEXT";
        if (!"TEXT".equals(msgType) && !"IMAGE".equals(msgType)) {
            throw BizException.badRequest("消息类型只能是 TEXT 或 IMAGE");
        }
        String receiverId;
        if (Util.hasText(req.getSessionId())) {
            String[] ids = Util.parseSessionId(req.getSessionId().trim());
            if (ids == null) {
                throw BizException.badRequest("会话不存在");
            }
            requireParticipant(ids, cu);
            receiverId = cu.getId().equals(ids[0]) ? ids[1] : ids[0];
        } else if (Util.hasText(req.getReceiverId()) && ObjectId.isValid(req.getReceiverId().trim())) {
            receiverId = req.getReceiverId().trim();
            if (receiverId.equals(cu.getId())) {
                throw BizException.badRequest("不能给自己发消息");
            }
        } else {
            throw BizException.badRequest("请指定会话或接收人");
        }
        ObjectId sender = new ObjectId(cu.getId());
        ObjectId receiver = new ObjectId(receiverId);
        ChatRecord r = new ChatRecord();
        r.setSessionId(Util.sessionId(cu.getId(), receiverId));
        r.setParticipants(List.of(sender, receiver));
        r.setSenderId(sender);
        r.setReceiverId(receiver);
        r.setContent(content);
        r.setMsgType(msgType);
        r.setRead(false);
        r.setSchool(Util.hasText(cu.getSchool()) ? cu.getSchool() : Constants.SCHOOL);
        r.setCampus(Constants.isValidCampus(cu.getCampus()) ? cu.getCampus() : "HANGKONG");
        r.setCreatedAt(DateTimeUtil.now());
        mongo.insert(r, "chat_record");
        return toMessageVO(r);
    }

    // ------------------------------------------------------------ 内部工具

    private void requireParticipant(String[] ids, CurrentUser cu) {
        if (!cu.getId().equals(ids[0]) && !cu.getId().equals(ids[1])) {
            throw BizException.forbidden("无权访问该会话");
        }
    }

    private ChatSessionVO buildSession(String meId, String peerId, String goodsId, String goodsTitle) {
        UserBrief peer = remote.user(peerId);
        if (peer == null) {
            throw BizException.notFound("对方用户不存在");
        }
        ChatSessionVO v = new ChatSessionVO();
        v.setSessionId(Util.sessionId(meId, peerId));
        v.setSellerId(peerId);
        MerchantBrief m = remote.merchantByUser(peerId);
        boolean peerIsMerchant = m != null && Util.hasText(m.getName());
        v.setSellerName(peerIsMerchant ? m.getName() : peer.getNickname());
        if (Util.hasText(goodsId)) {
            v.setGoodsId(goodsId);
            v.setGoodsTitle(goodsTitle);
            v.setKind("goods");
        }
        // 双方最近一次预约：补 goodsId / goodsTitle / appointId / kind
        try {
            ObjectId a1 = new ObjectId(meId);
            ObjectId a2 = new ObjectId(peerId);
            Appoint a = mongo.findOne(Query.query(Criteria.where("fromUserId").in(a1, a2)
                            .and("toUserId").in(a1, a2))
                    .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))).limit(1),
                    Appoint.class, "appoint");
            if (a != null) {
                v.setAppointId(Util.hex(a.getId()));
                boolean isService = a.getServiceId() != null;
                if (v.getKind() == null) {
                    v.setKind(isService ? "service" : "goods");
                }
                if (!Util.hasText(v.getGoodsId()) && a.getGoodsId() != null) {
                    v.setGoodsId(Util.hex(a.getGoodsId()));
                    v.setGoodsTitle(a.getTargetSnapshot() != null ? a.getTargetSnapshot().getTitle() : null);
                }
            }
        } catch (Exception ignored) {
            // 预约上下文仅用于展示，查询失败不影响会话
        }
        if (v.getKind() == null) {
            v.setKind(peerIsMerchant ? "service" : "goods");
        }
        return v;
    }

    private ChatMessageVO toMessageVO(ChatRecord r) {
        ChatMessageVO v = new ChatMessageVO();
        v.setId(Util.hex(r.getId()));
        v.setSessionId(r.getSessionId());
        List<String> parts = new ArrayList<>();
        if (r.getParticipants() != null) {
            for (ObjectId id : r.getParticipants()) {
                parts.add(id.toHexString());
            }
        }
        v.setParticipants(parts);
        v.setSenderId(Util.hex(r.getSenderId()));
        v.setReceiverId(Util.hex(r.getReceiverId()));
        v.setContent(r.getContent());
        v.setMsgType(r.getMsgType());
        v.setRead(r.getRead());
        v.setCreatedAt(r.getCreatedAt());
        return v;
    }
}
