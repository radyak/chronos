package net.fvogel.chronos.schema.domain.schema.service;

import jakarta.transaction.Transactional;
import net.fvogel.chronos.commons.exception.NotFoundException;
import net.fvogel.chronos.schema.config.caching.CachingConfig;
import net.fvogel.chronos.schema.config.i18n.I18nConstants;
import net.fvogel.chronos.schema.domain.schema.business.DefaultTypeAttributesRule;
import net.fvogel.chronos.schema.domain.schema.business.UniqueValidator;
import net.fvogel.chronos.schema.domain.schema.business.ValidationError;
import net.fvogel.chronos.schema.domain.schema.business.ValidationException;
import net.fvogel.chronos.schema.domain.schema.persistence.model.relation.RelationAttributePO;
import net.fvogel.chronos.schema.domain.schema.persistence.model.relation.RelationPO;
import net.fvogel.chronos.schema.domain.schema.persistence.model.type.TypeAttributePO;
import net.fvogel.chronos.schema.domain.schema.persistence.model.type.TypePO;
import net.fvogel.chronos.schema.domain.schema.persistence.repository.RelationAttributePORepository;
import net.fvogel.chronos.schema.domain.schema.persistence.repository.RelationPORepository;
import net.fvogel.chronos.schema.domain.schema.persistence.repository.TypeAttributePORepository;
import net.fvogel.chronos.schema.domain.schema.persistence.repository.TypePORepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

@Service
@Transactional
public class SchemaService {

    @Autowired
    TypePORepository typePORepository;
    @Autowired
    TypeAttributePORepository typeAttributePORepository;
    @Autowired
    RelationPORepository relationPORepository;
    @Autowired
    RelationAttributePORepository relationAttributePORepository;
    @Autowired
    DefaultTypeAttributesRule defaultTypeAttributesRule;
    @Autowired
    UniqueValidator uniqueValidator;

    /**
     * Finds the id of a stored element from a list of stored elements.
     * Searches by the key (via adapter function)
     * Returns null if there is no matching element, i.e. a new element.
     *
     * @param stored The stored element
     * @param keyOf  The adapter function to get the key
     * @param idOf   The adapter function to get the id
     * @param key    The key to search for
     * @param <T>    A class that should have an id and key
     * @return The id of the found, already persisted element, otherwise null (element is new)
     */
    private static <T> Long findStoredId(List<T> stored, Function<T, String> keyOf, Function<T, Long> idOf, String key) {
        return stored.stream()
                .filter(element -> keyOf.apply(element).equals(key))
                .map(idOf)
                .findFirst()
                .orElse(null);
    }

    private static ValidationError reservedKeyError(String field) {
        return new ValidationError(field, "Reserved", I18nConstants.Errors.RESERVED_KEY);
    }

    @Cacheable({CachingConfig.CacheNames.SCHEMA_CACHE})
    public Set<TypePO> allTypes() {
        return new HashSet<>(this.typePORepository.findAll());
    }

    @Cacheable({CachingConfig.CacheNames.TYPE_CACHE})
    public TypePO getTypeByKey(String key) {
        return this.typePORepository.findByKey(key).orElseThrow(NotFoundException::new);
    }

    @CacheEvict(
            value = {
                    CachingConfig.CacheNames.SCHEMA_CACHE,
                    CachingConfig.CacheNames.TYPE_CACHE
            },
            allEntries = true
    )
    public TypePO create(TypePO typePO) {
        // Ids are server-owned: a client-sent id would make the save merge into the row with that id, i.e. "create" could
        // overwrite any type.
        typePO.setId(null);
        typePO.getAttributes().forEach(attribute -> attribute.setId(null));
        typePO.getRelations().forEach(relation -> {
            relation.setId(null);
            relation.getAttributes().forEach(attribute -> attribute.setId(null));
        });
        return save(typePO);
    }

    /**
     * The type is identified by the path key, which must match the body. Client-sent ids are ignored: attributes and
     * relations are resolved by their keys within the stored type, i.e. elements with new keys are new.
     */
    @CacheEvict(
            value = {
                    CachingConfig.CacheNames.SCHEMA_CACHE,
                    CachingConfig.CacheNames.TYPE_CACHE
            },
            allEntries = true
    )
    public TypePO update(String key, TypePO typePO) {
        if (!key.equals(typePO.getKey())) {
            throw new ValidationException(List.of(
                    new ValidationError("key", "PathMatch", I18nConstants.Errors.KEY_MISMATCH)));
        }
        TypePO stored = typePORepository.findByKey(key).orElseThrow(NotFoundException::new);

        typePO.setId(stored.getId());
        typePO.getAttributes().forEach(attribute -> attribute.setId(
                findStoredId(stored.getAttributes(), TypeAttributePO::getKey, TypeAttributePO::getId, attribute.getKey())));
        typePO.getRelations().forEach(relation -> {
            RelationPO storedRelation = stored.getRelations().stream()
                    .filter(candidate -> candidate.getKey().equals(relation.getKey()))
                    .findFirst()
                    .orElse(null);
            relation.setId(storedRelation == null ? null : storedRelation.getId());
            List<RelationAttributePO> storedAttributes = storedRelation == null ? List.of() : storedRelation.getAttributes();
            relation.getAttributes().forEach(attribute -> attribute.setId(
                    findStoredId(storedAttributes, RelationAttributePO::getKey, RelationAttributePO::getId, attribute.getKey())));
        });
        return save(typePO);
    }

    /**
     * Saves the type as given, ids included; REST input goes through {@link #create} or {@link #update}.
     */
    @CacheEvict(
            value = {
                    CachingConfig.CacheNames.SCHEMA_CACHE,
                    CachingConfig.CacheNames.TYPE_CACHE
            },
            allEntries = true
    )
    public TypePO save(TypePO typePO) {
        uniqueValidator.validate(typePO);
        rejectDefaultAttributeKeys(typePO);

        for (TypeAttributePO attribute : typePO.getAttributes()) {
            this.typeAttributePORepository.save(attribute);
        }

        TypePO result = this.typePORepository.save(typePO);

        for (RelationPO relationPO : typePO.getRelations()) {
            relationPO.setSource(typePO);
            this.save(relationPO);
        }

        return result;
    }

    @CacheEvict(
            value = {
                    CachingConfig.CacheNames.TYPE_CACHE,
                    CachingConfig.CacheNames.SCHEMA_CACHE,
            },
            allEntries = true
    )
    public void delete(String key) {
        TypePO typePO = this.getTypeByKey(key);
        this.typePORepository.delete(typePO);
    }

    public RelationPO save(RelationPO relationPO) {
        uniqueValidator.validate(relationPO);
        rejectDefaultAttributeKeys(relationPO);

        for (RelationAttributePO attribute : relationPO.getAttributes()) {
            this.relationAttributePORepository.save(attribute);
        }
        return this.relationPORepository.save(relationPO);
    }

    /**
     * Helper for test data to check if there are types already stored.
     *
     * @return The total number of stored types
     */
    public long typeCount() {
        return this.typePORepository.count();
    }

    /**
     * Default attributes apply to every type and are never stored with one, so their keys are reserved.
     */
    private void rejectDefaultAttributeKeys(TypePO typePO) {
        List<ValidationError> errors = new ArrayList<>();
        for (int i = 0; i < typePO.getAttributes().size(); i++) {
            if (defaultTypeAttributesRule.isDefaultTypeAttribute(typePO.getAttributes().get(i).getKey())) {
                errors.add(reservedKeyError("attributes[" + i + "].key"));
            }
        }
        for (int i = 0; i < typePO.getRelations().size(); i++) {
            errors.addAll(defaultAttributeKeyErrors(typePO.getRelations().get(i), "relations[" + i + "]."));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void rejectDefaultAttributeKeys(RelationPO relationPO) {
        List<ValidationError> errors = defaultAttributeKeyErrors(relationPO, "");
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private List<ValidationError> defaultAttributeKeyErrors(RelationPO relationPO, String path) {
        List<ValidationError> errors = new ArrayList<>();
        for (int i = 0; i < relationPO.getAttributes().size(); i++) {
            if (defaultTypeAttributesRule.isDefaultRelationAttribute(relationPO.getAttributes().get(i).getKey())) {
                errors.add(reservedKeyError(path + "attributes[" + i + "].key"));
            }
        }
        return errors;
    }

}
