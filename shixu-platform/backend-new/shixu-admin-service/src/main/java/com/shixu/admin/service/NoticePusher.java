package com.shixu.admin.service;

import com.shixu.admin.feign.SocialNoticeClient;
import com.shixu.common.Constants;
import com.shixu.common.dto.NoticeCreateRequest;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** 管理动作的站内通知：经履约社交服务写入 notice，school / campus 取接收人账号快照 */
@Slf4j
@Component
public class NoticePusher {

    private final SocialNoticeClient socialNoticeClient;
    private final MongoTemplate mongo;

    public NoticePusher(SocialNoticeClient socialNoticeClient, MongoTemplate mongo) {
        this.socialNoticeClient = socialNoticeClient;
        this.mongo = mongo;
    }

    public void toUser(String userId, String title, String content, String bizType, String bizId) {
        if (userId == null || !ObjectId.isValid(userId)) {
            return;
        }
        String school = Constants.SCHOOL;
        String campus = "HANGKONG";
        Document u = mongo.findById(new ObjectId(userId), Document.class, "user");
        if (u != null) {
            if (u.getString("school") != null && !u.getString("school").isBlank()) {
                school = u.getString("school");
            }
            if (Constants.isValidCampus(u.getString("campus"))) {
                campus = u.getString("campus");
            }
        }
        NoticeCreateRequest req = new NoticeCreateRequest();
        req.setUserId(userId);
        req.setType(Constants.NOTICE_SYSTEM);
        req.setTitle(truncate(title, 50));
        req.setContent(truncate(content, 500));
        req.setBizType(bizType);
        req.setBizId(bizId);
        req.setSchool(school);
        req.setCampus(campus);
        try {
            socialNoticeClient.createNotice(req);
        } catch (Exception e) {
            log.warn("推送站内通知失败 userId={}: {}", userId, e.getMessage());
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
