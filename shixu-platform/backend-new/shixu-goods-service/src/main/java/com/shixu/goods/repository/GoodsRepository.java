package com.shixu.goods.repository;

import com.shixu.goods.entity.Goods;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface GoodsRepository extends MongoRepository<Goods, ObjectId> {
}
