package com.shixu.goods.service;

import com.shixu.common.dto.UserBrief;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.entity.Goods;
import com.shixu.goods.feign.UserDirectory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 把 Goods 文档组装成 GoodsItemVO：批量补齐卖家昵称与信用分（Feign 调用户服务） */
@Component
public class GoodsAssembler {

    private final UserDirectory users;

    public GoodsAssembler(UserDirectory users) {
        this.users = users;
    }

    public List<GoodsItemVO> toItems(Collection<Goods> list) {
        List<String> ids = list.stream().map(g -> GoodsService.hex(g.getUserId())).filter(Objects::nonNull).distinct().toList();
        Map<String, UserBrief> sellers = users.batch(ids);
        List<GoodsItemVO> out = new ArrayList<>();
        for (Goods g : list) {
            out.add(GoodsItemVO.from(g, sellers.get(GoodsService.hex(g.getUserId()))));
        }
        return out;
    }
}
