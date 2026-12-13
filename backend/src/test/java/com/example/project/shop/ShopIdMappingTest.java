package com.example.project.shop;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.convert.QueryMapper;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopIdMappingTest {
    @Test
    void numericAndObjectIdShapedStringsAreStoredAndQueriedAsStrings() {
        var context = new MongoMappingContext();
        var conversions = MongoCustomConversions.create(adapter -> {});
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
        var converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
        converter.setCustomConversions(conversions);
        converter.afterPropertiesSet();
        var queryMapper = new QueryMapper(converter);

        for (String id : new String[] {"7", Shop.newId()}) {
            var shop = new Shop("Test shop");
            shop.setId(id);
            var stored = new Document();
            converter.write(shop, stored);
            assertEquals(id, stored.get("_id"));
            assertEquals(id, converter.read(Shop.class, stored).getId());

            var query = queryMapper.getMappedObject(new Document("_id", id), context.getRequiredPersistentEntity(Shop.class));
            assertEquals(id, query.get("_id"));
        }
    }
}
