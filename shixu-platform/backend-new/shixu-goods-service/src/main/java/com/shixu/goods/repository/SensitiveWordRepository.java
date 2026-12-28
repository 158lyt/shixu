package com.shixu.goods.repository;

import com.shixu.goods.entity.SensitiveWord;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SensitiveWordRepository extends MongoRepository<SensitiveWord, ObjectId> {

    List<SensitiveWord> findByEnabledTrue();
}
