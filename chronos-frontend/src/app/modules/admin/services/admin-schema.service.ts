import { computed, inject, Injectable, ResourceRef, signal, Signal } from '@angular/core';
import { AdminConfirmService } from './admin-confirm.service';
import { DeleteResult } from './delete-result.model';
import { catchError, firstValueFrom, from, map, Observable, of, tap } from 'rxjs';
import { SchemaTypeAO } from 'src/app/common/model/schema/admin/type.ao';
import { TypeMapper } from 'src/app/common/model/schema/mappers/type.mapper';
import { NotificationService } from 'src/app/common/components/notifications/notification.service';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { AttributeMapper } from 'src/app/common/model/schema/mappers/attribute.mapper';
import { SchemaResponseDTO } from 'src/app/common/model/schema/schema-response.dto';
import { SchemaClient } from '../../public/clients/schema.client';
import { AdminSchemaClient } from '../clients/admin-schema.client';
import { ErrorResponseDTO } from 'src/app/common/model/error-response.dto';
import { sortByOrder } from 'src/app/common/util/array-utils';


@Injectable({
  providedIn: 'root',
})
export class AdminSchemaService {

  // Injected Dependencies
  private schemaClient = inject(SchemaClient);
  private adminSchemaClient = inject(AdminSchemaClient);
  private confirmService = inject(AdminConfirmService);
  private notificationService = inject(NotificationService);

  // "Cache"
  public readonly schema = toSignal(this.schemaClient.getSchema());
  public readonly defaultTypeAttributes = computed(() => this.schema()?.types.defaultAttributes?.map(AttributeMapper.dtoToAo) ?? []);
  public readonly defaultRelationAttributes = computed(() => this.schema()?.relations.defaultAttributes?.map(AttributeMapper.dtoToAo) ?? []);

  public allTypes(reloadTrigger: Signal<number> = signal(0)): ResourceRef<SchemaTypeAO[] | undefined> {
    return rxResource({
      params: () => reloadTrigger?.(),
      stream: () => this.schemaClient.getSchema().pipe(
          map((schemaDto: SchemaResponseDTO) =>
            (schemaDto?.types.elements ?? []).map(type => TypeMapper.dtoToAo(type, schemaDto))
          )
        )
    });
  }

  public schemaTypeResource(typeIdentifier: string): ResourceRef<SchemaTypeAO | undefined> {
    return rxResource({
      stream: () => {
        if (!typeIdentifier) {
          return of({
            defaultAttributes: this.defaultTypeAttributes().sort(sortByOrder),
          } as SchemaTypeAO);
        }
        return this.schemaClient.getType(typeIdentifier).pipe(
          map(TypeMapper.fromSchemaResponseDTO)
        );
      },
    });
  }

  public saveType(type: SchemaTypeAO): Observable<void> {
    return this.adminSchemaClient.saveType(type).pipe(
      catchError((err: any, caught: Observable<void>) => {
        this.notificationService.error(`Error while saving type "${type.key}"`);
        throw err as ErrorResponseDTO;
      }),
      tap(() => {
        this.notificationService.success(`Type "${type.key}" saved successfully`);
      })
    );
  }

  public deleteType(type: SchemaTypeAO): Observable<DeleteResult> {
    return from(
      this.confirmService.confirm(
        `Confirm Delete ${type.key}`,
        `Do you want to delete schema type ${type?.key}?`
      ).then(
        (): Promise<DeleteResult> =>
          firstValueFrom(this.adminSchemaClient.deleteType(type)).then(
            () => {
              this.notificationService.success(`Type "${type.key}" deleted successfully`);
              return 'deleted';
            },
            (err) => {
              this.notificationService.error(`Error while deleting type "${type.key}"`);
              throw new Error("Type not deleted");
            }
          ),
        (): DeleteResult => 'cancelled'
      )
    );
  }

}
