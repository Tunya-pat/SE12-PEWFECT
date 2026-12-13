package com.example.project.shop;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.UpdateOptions;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.not;
import static com.mongodb.client.model.Filters.type;
import static org.bson.BsonType.STRING;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class ShopCollectionMigration implements CommandLineRunner {
    private static final String MIGRATION = "unify_shop_collections";
    private final MongoTemplate mongo;

    ShopCollectionMigration(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void run(String... args) {
        MongoCollection<Document> migrations = mongo.getCollection("schema_migrations");
        if (migrations.find(eq("_id", MIGRATION)).first() != null) return;

        MongoCollection<Document> shops = mongo.getCollection(mongo.getCollectionName(Shop.class));
        try (var legacy = shops.find(not(type("_id", STRING))).iterator()) {
            while (legacy.hasNext()) {
                Document source = legacy.next();
                copyShop(shops, source);
                // MongoDB cannot change an existing _id. Remove the original only after the copy is verified.
                shops.deleteOne(eq("_id", source.get("_id")));
            }
        }
        try (var previous = mongo.getCollection("s9_shops").find().iterator()) {
            while (previous.hasNext()) {
                copyShop(shops, previous.next());
            }
        }

        // The old S9 collection stays available as a backup. The marker prevents re-importing deleted shops.
        migrations.updateOne(eq("_id", MIGRATION), new Document("$set", new Document("complete", true)),
                new UpdateOptions().upsert(true));
    }

    private void copyShop(MongoCollection<Document> shops, Document source) {
        Object oldId = source.get("_id");
        String id = oldId instanceof ObjectId objectId ? objectId.toHexString() : oldId.toString();
        Document fields = new Document(source);
        fields.remove("_id");
        fields.remove("_class");
        if (fields.get("address") == null && fields.get("location") != null) {
            fields.put("address", fields.get("location"));
        }

        var filter = eq("_id", id);
        shops.updateOne(filter, new Document("$setOnInsert", fields), new UpdateOptions().upsert(true));
        Document saved = shops.find(filter).first();
        Document expected = new Document(fields).append("_id", id);
        if (saved == null || !expected.equals(saved)) {
            throw new IllegalStateException("Shop migration found conflicting data for ID " + id);
        }
    }
}
