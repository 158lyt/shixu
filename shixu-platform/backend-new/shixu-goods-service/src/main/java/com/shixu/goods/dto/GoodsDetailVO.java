package com.shixu.goods.dto;

import com.shixu.common.dto.UserBrief;
import com.shixu.goods.entity.Goods;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.beans.BeanUtils;

import java.util.ArrayList;
import java.util.List;

/** 物品详情 = GoodsItemVO + description、images、collected、isOwner */
@Data
@EqualsAndHashCode(callSuper = true)
public class GoodsDetailVO extends GoodsItemVO {
    private String description;
    private List<String> images;
    private Boolean collected;
    private Boolean isOwner;

    public static GoodsDetailVO from(Goods g, UserBrief seller, boolean collected, boolean isOwner) {
        GoodsDetailVO v = new GoodsDetailVO();
        BeanUtils.copyProperties(GoodsItemVO.from(g, seller), v);
        v.setDescription(g.getDescription());
        v.setImages(g.getImages() == null ? new ArrayList<>() : g.getImages());
        v.setCollected(collected);
        v.setIsOwner(isOwner);
        return v;
    }
}
