package net.fvogel.chronos.schema.domain.schema.rest;

import jakarta.validation.Valid;
import net.fvogel.chronos.commons.model.schema.SchemaResponse;
import net.fvogel.chronos.schema.domain.schema.persistence.model.type.TypePO;
import net.fvogel.chronos.schema.domain.schema.rest.mappers.ModelMapper;
import net.fvogel.chronos.schema.domain.schema.service.SchemaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/schema/admin")
public class AdminSchemaController {

    @Autowired
    SchemaService schemaService;

    @Autowired
    ModelMapper modelMapper;

    @PostMapping("/types")
    public SchemaResponse createType(@Valid @RequestBody TypePO typePO) {
        schemaService.create(typePO);
        return toResponse(schemaService.getTypeByKey(typePO.getKey()));
    }

    @PutMapping("/types/{key}")
    public SchemaResponse updateType(@Valid @RequestBody TypePO typePO,
                                     @PathVariable String key) {
        schemaService.update(key, typePO);

        /**
         * The response is built from the saved body, which carries the stored ids after the update.
         * TODO(GH-58): Respond with the stored state once the PO mapper exists (remediation section 3, [L-1]); reading it
         * back in this request would see Hibernate's merge copies of new relations.
         */
        return toResponse(typePO);
    }

    @DeleteMapping("/types/{key}")
    public void deleteType(@PathVariable("key") String key) {
        schemaService.delete(key);
    }

    private SchemaResponse toResponse(TypePO typePO) {
        SchemaResponse response = new SchemaResponse();
        modelMapper.extractToResponseDto(typePO, response);

        response.getMeta().setBase(typePO.getKey());
        response.getMeta().setDepth(1);

        return response;
    }

}
