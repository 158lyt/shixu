package com.shixu.goods.service;

import com.shixu.goods.entity.SensitiveWord;
import com.shixu.goods.repository.SensitiveWordRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 敏感词初筛：把 title、description 与 tags 拼接后，对 enabled = true 的词做包含匹配。
 * 命中返回形如「热得快」（违规电器）的文字（用于写 auditRemark 与通知），未命中返回 null。
 */
@Service
public class SensitiveWordService {

    private static final Map<String, String> CATEGORY_NAMES = Map.of(
            "PROHIBITED_ITEM", "违禁物品",
            "APPLIANCE", "违规电器",
            "INFRINGEMENT", "侵权内容",
            "AD", "广告引流",
            "ABUSE", "辱骂不当",
            "OTHER", "其他"
    );

    private final SensitiveWordRepository sensitiveWordRepository;

    public SensitiveWordService(SensitiveWordRepository sensitiveWordRepository) {
        this.sensitiveWordRepository = sensitiveWordRepository;
    }

    public String screen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String lower = text.toLowerCase();
        List<String> hits = new ArrayList<>();
        for (SensitiveWord w : sensitiveWordRepository.findByEnabledTrue()) {
            String word = w.getWord();
            if (word == null || word.isBlank()) {
                continue;
            }
            if (lower.contains(word.toLowerCase())) {
                hits.add("「" + word + "」（" + CATEGORY_NAMES.getOrDefault(w.getCategory(), String.valueOf(w.getCategory())) + "）");
            }
        }
        return hits.isEmpty() ? null : String.join("、", hits);
    }
}
