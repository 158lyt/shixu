package com.shixu.admin.service;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.AnnouncementAdminVO;
import com.shixu.admin.dto.SensitiveWordVO;
import com.shixu.admin.entity.Announcement;
import com.shixu.admin.entity.SensitiveWord;
import com.shixu.common.BizException;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 平台公告（发布 → 撤回，撤回不可恢复）与敏感词库维护 */
@Service
public class AdminNoticeService {

    private static final Set<String> WORD_CATEGORIES = Set.of(
            "PROHIBITED_ITEM", "APPLIANCE", "INFRINGEMENT", "AD", "ABUSE", "OTHER");

    private final MongoTemplate mongo;
    private final OperLogService operLogService;

    public AdminNoticeService(MongoTemplate mongo, OperLogService operLogService) {
        this.mongo = mongo;
        this.operLogService = operLogService;
    }

    // ------------------------------------------------------------ 公告

    public PageResult<AnnouncementAdminVO> list(Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        long total = mongo.count(new Query(), Announcement.class, "announcement");
        List<Announcement> list = mongo.find(Query.query(new Criteria())
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Announcement.class, "announcement");
        List<AnnouncementAdminVO> out = new ArrayList<>();
        for (Announcement a : list) {
            out.add(toVO(a));
        }
        return PageResult.of(out, total, p, s);
    }

    public AnnouncementAdminVO create(AdminRequests.NoticeRequest req, CurrentUser cu) {
        String title = req == null || req.getTitle() == null ? null : req.getTitle().trim();
        String content = req == null || req.getContent() == null ? null : req.getContent().trim();
        if (title == null || title.isEmpty() || title.length() > 50) {
            throw BizException.badRequest("公告标题需为 1–50 字");
        }
        if (content == null || content.isEmpty() || content.length() > 500) {
            throw BizException.badRequest("公告内容需为 1–500 字");
        }
        Announcement a = new Announcement();
        a.setTitle(title);
        a.setContent(content);
        a.setStatus("PUBLISHED");
        a.setPublisherId(new ObjectId(cu.getId()));
        a.setCreatedAt(DateTimeUtil.now());
        mongo.insert(a, "announcement");
        operLogService.log(cu, "PUBLISH_ANNOUNCEMENT", "ANNOUNCEMENT", a.getId().toHexString(), "发布公告《" + title + "》");
        return toVO(a);
    }

    public AnnouncementAdminVO withdraw(String id, CurrentUser cu) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("公告不存在");
        }
        Announcement a = mongo.findById(new ObjectId(id), Announcement.class, "announcement");
        if (a == null) {
            throw BizException.notFound("公告不存在");
        }
        if (!"PUBLISHED".equals(a.getStatus())) {
            throw BizException.conflict("公告已撤回，不可恢复");
        }
        LocalDateTime now = DateTimeUtil.now();
        a.setStatus("WITHDRAWN");
        a.setWithdrawnBy(new ObjectId(cu.getId()));
        a.setWithdrawnAt(now);
        mongo.save(a, "announcement");
        operLogService.log(cu, "WITHDRAW_ANNOUNCEMENT", "ANNOUNCEMENT", id, "撤回公告《" + a.getTitle() + "》");
        return toVO(a);
    }

    private AnnouncementAdminVO toVO(Announcement a) {
        AnnouncementAdminVO v = new AnnouncementAdminVO();
        v.setId(a.getId() == null ? null : a.getId().toHexString());
        v.setTitle(a.getTitle());
        v.setContent(a.getContent());
        v.setStatus(a.getStatus());
        v.setPublisherId(a.getPublisherId() == null ? null : a.getPublisherId().toHexString());
        v.setWithdrawnBy(a.getWithdrawnBy() == null ? null : a.getWithdrawnBy().toHexString());
        v.setWithdrawnAt(a.getWithdrawnAt());
        v.setCreatedAt(a.getCreatedAt());
        return v;
    }

    // ------------------------------------------------------------ 敏感词（P2）

    public List<SensitiveWordVO> wordList() {
        List<SensitiveWord> list = mongo.find(Query.query(new Criteria())
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))), SensitiveWord.class, "sensitive_word");
        List<SensitiveWordVO> out = new ArrayList<>();
        for (SensitiveWord w : list) {
            out.add(toWordVO(w));
        }
        return out;
    }

    public SensitiveWordVO wordCreate(AdminRequests.SensitiveWordRequest req, CurrentUser cu) {
        String word = req == null || req.getWord() == null ? "" : req.getWord().trim();
        if (word.isEmpty() || word.length() > 20) {
            throw BizException.badRequest("敏感词长度需为 1–20 字");
        }
        String category = req.getCategory() == null ? null : req.getCategory().trim();
        if (category == null || !WORD_CATEGORIES.contains(category)) {
            throw BizException.badRequest("敏感词分类不正确");
        }
        if (mongo.exists(Query.query(Criteria.where("word").is(word)), "sensitive_word")) {
            throw BizException.conflict("该敏感词已存在");
        }
        SensitiveWord w = new SensitiveWord();
        w.setWord(word);
        w.setCategory(category);
        w.setEnabled(req.getEnabled() == null ? Boolean.TRUE : req.getEnabled());
        w.setCreatedBy(new ObjectId(cu.getId()));
        w.setCreatedAt(DateTimeUtil.now());
        try {
            mongo.insert(w, "sensitive_word");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("该敏感词已存在");
        }
        return toWordVO(w);
    }

    public SensitiveWordVO wordUpdate(String id, AdminRequests.SensitiveWordRequest req, CurrentUser cu) {
        SensitiveWord w = requireWord(id);
        if (req != null) {
            if (req.getWord() != null) {
                String word = req.getWord().trim();
                if (word.isEmpty() || word.length() > 20) {
                    throw BizException.badRequest("敏感词长度需为 1–20 字");
                }
                if (!word.equals(w.getWord())) {
                    boolean used = mongo.exists(Query.query(Criteria.where("word").is(word).and("_id").ne(w.getId())),
                            "sensitive_word");
                    if (used) {
                        throw BizException.conflict("该敏感词已存在");
                    }
                    w.setWord(word);
                }
            }
            if (req.getCategory() != null) {
                String category = req.getCategory().trim();
                if (!WORD_CATEGORIES.contains(category)) {
                    throw BizException.badRequest("敏感词分类不正确");
                }
                w.setCategory(category);
            }
            if (req.getEnabled() != null) {
                w.setEnabled(req.getEnabled());
            }
        }
        try {
            mongo.save(w, "sensitive_word");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("该敏感词已存在");
        }
        return toWordVO(w);
    }

    public void wordDelete(String id) {
        SensitiveWord w = requireWord(id);
        mongo.remove(Query.query(Criteria.where("_id").is(w.getId())), "sensitive_word");
    }

    private SensitiveWord requireWord(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("敏感词不存在");
        }
        SensitiveWord w = mongo.findById(new ObjectId(id), SensitiveWord.class, "sensitive_word");
        if (w == null) {
            throw BizException.notFound("敏感词不存在");
        }
        return w;
    }

    private SensitiveWordVO toWordVO(SensitiveWord w) {
        SensitiveWordVO v = new SensitiveWordVO();
        v.setId(w.getId() == null ? null : w.getId().toHexString());
        v.setWord(w.getWord());
        v.setCategory(w.getCategory());
        v.setEnabled(w.getEnabled());
        v.setCreatedBy(w.getCreatedBy() == null ? null : w.getCreatedBy().toHexString());
        v.setCreatedAt(w.getCreatedAt());
        return v;
    }
}
