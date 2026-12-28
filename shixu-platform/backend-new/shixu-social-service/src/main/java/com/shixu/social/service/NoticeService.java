package com.shixu.social.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.NoticeCreateRequest;
import com.shixu.common.dto.UserBrief;
import com.shixu.social.dto.AnnouncementVO;
import com.shixu.social.dto.NoticeVO;
import com.shixu.social.entity.Announcement;
import com.shixu.social.entity.Notice;
import com.shixu.social.feign.RemoteServices;
import com.shixu.social.support.Util;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 个人站内消息与平台公告（只读） */
@Service
public class NoticeService {

    public static final Set<String> NOTICE_TYPES = Set.of("MATCH", "APPOINT", "EVALUATE", "SYSTEM");
    public static final Set<String> BIZ_TYPES = Set.of("GOODS", "APPOINT", "EVALUATE", "WANT_BUY", "REPORT");

    private final MongoTemplate mongo;
    private final RemoteServices remote;

    public NoticeService(MongoTemplate mongo, RemoteServices remote) {
        this.mongo = mongo;
        this.remote = remote;
    }

    // ------------------------------------------------------------ 写入（内部接口 + 各业务共用）

    /** 写一条个人站内消息；bizType 与 bizId 必须成对出现且合法，否则都不写 */
    public Notice create(NoticeCreateRequest req) {
        if (req == null || !Util.hasText(req.getUserId()) || !ObjectId.isValid(req.getUserId())) {
            throw BizException.badRequest("消息接收人不能为空");
        }
        String type = NOTICE_TYPES.contains(req.getType()) ? req.getType() : Constants.NOTICE_SYSTEM;
        String title = Util.hasText(req.getTitle()) ? Util.truncate(req.getTitle().trim(), 50) : "站内消息";
        String content = Util.hasText(req.getContent()) ? Util.truncate(req.getContent().trim(), 500) : title;
        Notice n = new Notice();
        n.setUserId(new ObjectId(req.getUserId()));
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        if (Util.hasText(req.getBizType()) && Util.hasText(req.getBizId())
                && BIZ_TYPES.contains(req.getBizType()) && ObjectId.isValid(req.getBizId())) {
            n.setBizType(req.getBizType());
            n.setBizId(new ObjectId(req.getBizId()));
        }
        n.setRead(false);
        n.setSchool(Util.hasText(req.getSchool()) ? Util.truncate(req.getSchool().trim(), 30) : Constants.SCHOOL);
        n.setCampus(Constants.isValidCampus(req.getCampus()) ? req.getCampus() : "HANGKONG");
        n.setCreatedAt(DateTimeUtil.now());
        mongo.insert(n, "notice");
        return n;
    }

    /** 给某用户推一条消息：school / campus 取接收人账号快照（取不到时用 fallback） */
    public void notifyUser(String userId, String type, String title, String content, String bizType, String bizId,
                           String fallbackSchool, String fallbackCampus) {
        if (!Util.hasText(userId) || !ObjectId.isValid(userId)) {
            return;
        }
        String school = fallbackSchool;
        String campus = fallbackCampus;
        UserBrief u = remote.user(userId);
        if (u != null) {
            if (Util.hasText(u.getSchool())) {
                school = u.getSchool();
            }
            if (Constants.isValidCampus(u.getCampus())) {
                campus = u.getCampus();
            }
        }
        NoticeCreateRequest req = new NoticeCreateRequest();
        req.setUserId(userId);
        req.setType(type);
        req.setTitle(title);
        req.setContent(content);
        req.setBizType(bizType);
        req.setBizId(bizId);
        req.setSchool(school);
        req.setCampus(campus);
        try {
            create(req);
        } catch (Exception e) {
            // 通知失败不影响主流程
        }
    }

    // ------------------------------------------------------------ 个人消息接口

    public PageResult<NoticeVO> my(CurrentUser cu, String type, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("userId").is(new ObjectId(cu.getId())));
        if (Util.hasText(type)) {
            if (!NOTICE_TYPES.contains(type.trim())) {
                throw BizException.badRequest("消息类型不正确");
            }
            ands.add(Criteria.where("type").is(type.trim()));
        }
        Criteria c = new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), Notice.class, "notice");
        List<Notice> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Notice.class, "notice");
        List<NoticeVO> out = new ArrayList<>();
        for (Notice n : list) {
            out.add(toVO(n));
        }
        return PageResult.of(out, total, p, s);
    }

    public long unreadCount(CurrentUser cu) {
        return mongo.count(Query.query(Criteria.where("userId").is(new ObjectId(cu.getId())).and("read").is(false)),
                Notice.class, "notice");
    }

    public NoticeVO markRead(String id, CurrentUser cu) {
        Notice n = requireNotice(id);
        if (!n.getUserId().toHexString().equals(cu.getId())) {
            throw BizException.forbidden("无权操作该消息");
        }
        n.setRead(true);
        mongo.save(n, "notice");
        return toVO(n);
    }

    public long readAll(CurrentUser cu) {
        var res = mongo.updateMulti(Query.query(Criteria.where("userId").is(new ObjectId(cu.getId())).and("read").is(false)),
                new Update().set("read", true), "notice");
        return res.getModifiedCount();
    }

    // ------------------------------------------------------------ 平台公告（公开）

    public PageResult<AnnouncementVO> announcements(Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria c = Criteria.where("status").is("PUBLISHED");
        long total = mongo.count(Query.query(c), Announcement.class, "announcement");
        List<Announcement> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Announcement.class, "announcement");
        List<AnnouncementVO> out = new ArrayList<>();
        for (Announcement a : list) {
            AnnouncementVO v = new AnnouncementVO();
            v.setId(Util.hex(a.getId()));
            v.setTitle(a.getTitle());
            v.setContent(a.getContent());
            v.setStatus(a.getStatus());
            v.setPublisherId(Util.hex(a.getPublisherId()));
            v.setCreatedAt(a.getCreatedAt());
            out.add(v);
        }
        return PageResult.of(out, total, p, s);
    }

    private Notice requireNotice(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("消息不存在");
        }
        Notice n = mongo.findById(new ObjectId(id), Notice.class, "notice");
        if (n == null) {
            throw BizException.notFound("消息不存在");
        }
        return n;
    }

    private NoticeVO toVO(Notice n) {
        NoticeVO v = new NoticeVO();
        v.setId(Util.hex(n.getId()));
        v.setType(n.getType());
        v.setTitle(n.getTitle());
        v.setContent(n.getContent());
        v.setBizType(n.getBizType());
        v.setBizId(Util.hex(n.getBizId()));
        v.setRead(n.getRead());
        v.setCreatedAt(n.getCreatedAt());
        return v;
    }
}
