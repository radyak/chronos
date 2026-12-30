package net.fvogel.chronos.data.service;

import net.fvogel.chronos.commons.exception.NotFoundException;
import net.fvogel.chronos.data.model.dto.CountResultDTO;
import net.fvogel.chronos.data.model.internal.Entry;
import net.fvogel.chronos.data.model.internal.MetaInfo;
import net.fvogel.chronos.data.model.internal.RelationRecord;
import net.fvogel.chronos.data.model.query.list.ListQuery;
import net.fvogel.chronos.data.model.query.mesh.MeshQuery;
import net.fvogel.chronos.data.service.validation.ValidationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Domain layer Service for Entries.
 */
@Service
@Transactional
public class DataService {

    private static final Logger logger = LoggerFactory.getLogger(DataService.class);

    @Autowired
    private CypherService cypherService;

    @Autowired
    private SecurityService securityService;

    @Autowired
    private ValidationService validationService;

    /**
     * Returns a flat list of entries without relations or related entries.
     * Can take criteria for filtering and sorting entries, plus pagination.
     *
     * @param query The list query that my contain entry filters, sorting and pagination params.
     * @return The resulting list.
     */
    public List<Entry> list(ListQuery query) {
        return cypherService.list(query);
    }

    /**
     * Queries for entries and relations between them, matching conditions given by the query.
     * Returns a list of matching {@link RelationRecord}s, that can be assembled to a compact result with deduped
     * entries and relations.
     *
     * @param query The mesh query that my contain entry filters, sorting and pagination params.
     * @return The resulting list or records.
     */
    public List<RelationRecord> mesh(MeshQuery query) {
        return cypherService.mesh(query);
    }

    /**
     * Returns a single entry, identified by key, without relations or related entries.
     *
     * @param key The key of the targeted entry.
     * @return An {@link Optional} of the targeted entry.
     */
    public Optional<Entry> findByKey(String key) {
        return cypherService.findByKey(key);
    }

    public List<CountResultDTO> statistics() {
        return cypherService.statistics();
    }

    /**
     *
     */
    public Entry create(Entry entry) {
        // Server-owned fields are never taken from the client:
        // - The element id is assigned by the store
        entry.setElementId(null);

        // - The meta info is new
        MetaInfo meta = new MetaInfo();
        meta.setCreateAuthor(securityService.getUsername());
        entry.set_meta(meta);

        validationService.validate(entry);

        return cypherService.create(entry);
    }

    public Entry update(String key, Entry entry) {
        // The entry's identity comes from the path key, its server-owned fields from the stored entry; client-sent ids and
        // meta info are ignored.
        Entry existing = this.findByKey(key).orElseThrow(NotFoundException::new);
        entry.setElementId(existing.getElementId());
        entry.set_meta(existing.get_meta());
        entry.get_meta().update(securityService.getUsername());
        entry.setLabels(existing.getLabels());

        validationService.validate(entry);

        return cypherService.update(key, entry);
    }

    public void deleteByKey(String key) {
        Entry existing = findByKey(key).orElseThrow(NotFoundException::new);
        String label = existing.getLabels().stream().findFirst().orElseThrow(NotFoundException::new);

        cypherService.delete(label, key);
    }

    public boolean isAttributeUnique(String key, Object value, String elementId) {
        return cypherService.isAttributeUnique(key, value, elementId);
    }

}
