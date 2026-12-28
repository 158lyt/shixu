package com.shixu.goods.repository;

import com.shixu.goods.entity.Collect;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface CollectRepository extends MongoRepository<Collect, ObjectId> {

    boolean existsByUserIdAndGoodsId(ObjectId userId, ObjectId goodsId);

    Optional<Collect> findByUserIdAndGoodsId(ObjectId userId, ObjectId goodsId);

    long deleteByUserIdAndGoodsId(ObjectId userId, ObjectId goodsId);
}
