import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal, Signal, WritableSignal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { FaIconLibrary, FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { fas } from '@fortawesome/free-solid-svg-icons';
import { firstValueFrom, map } from 'rxjs';
import { EntityNetworkGraphComponent } from 'src/app/common/components/graphs/entity-network-graph/entity-network-graph.component';
import { TooltipComponent } from 'src/app/common/components/tooltip/tooltip.component';
import { IconConstants } from 'src/app/common/constants/icon.constants';
import { FilterOperator } from 'src/app/common/model/data/common/filter-operator.dto';
import { MeshQueryDTO } from 'src/app/common/model/data/query/mesh-query.model.dto';
import { EntryDTO } from 'src/app/common/model/data/response/entry.dto';
import { ApiErrorDTO } from 'src/app/common/model/error-response.dto';
import { ElementAttributePipe } from 'src/app/common/util/element-attribute.pipe';
import { HistoricalDataService } from 'src/app/modules/public/services/historical-data.service';
import { CREATE_ROUTE_KEYWORD } from '../../../admin.routes';
import { AdminConfirmService } from '../../../services/admin-confirm.service';
import { AdminDataService } from '../../../services/admin-data.service';
import { AdminSchemaService } from '../../../services/admin-schema.service';
import { DynamicInputComponent } from './dynamic-input/dynamic-input.component';
import { EntryAttributeFormService } from './entry-attribute-form.service';
import { EntryFormMapper } from './entry-form.mapper';
import { RelationDTO } from 'src/app/common/model/data/response/relation.dto';

@Component({
  selector: 'chronos-edit-entry',
  imports: [
    FontAwesomeModule,
    ReactiveFormsModule,
    DynamicInputComponent,
    TooltipComponent,
    ElementAttributePipe,
    DatePipe,
    EntityNetworkGraphComponent
],
  templateUrl: './edit-entry.component.html',
  styleUrl: './edit-entry.component.scss',
})
export class EditEntryComponent {

  // Subject / Model
  protected entry: WritableSignal<EntryDTO> = signal({
    elementId: '',
    labels: [],
    attributes: {}
  });

  // Icons
  protected cancelIcon = IconConstants.ICON_CANCEL;
  protected saveIcon = IconConstants.ICON_SAVE;
  protected deleteIcon = IconConstants.ICON_DELETE;
  protected questionIcon = IconConstants.ICON_HELP;

  // Dependencies
  private route: ActivatedRoute = inject(ActivatedRoute);
  private router: Router = inject(Router);
  private adminConfirmService: AdminConfirmService = inject(AdminConfirmService);
  private fb: FormBuilder = inject(FormBuilder);
  private faLib = inject(FaIconLibrary);
  private entryAttributeFormService = inject(EntryAttributeFormService);
  private adminDataService = inject(AdminDataService);
  private historicalDataService = inject(HistoricalDataService);

  // Derived Data Fields
  protected entryId = toSignal(
    this.route.params.pipe(
      map(params => params['id']),
      map(id => id === CREATE_ROUTE_KEYWORD ? null : id)
    ),
    { initialValue: null }
  );
  protected meshParams: Signal<MeshQueryDTO> = computed(() => ({
    entryFilters: [
      {
        attribute: 'key',
        operator: FilterOperator.EQUAL,
        value: this.entryId()
      }
    ],
    relationFilters: [
      {
        types: ['*']
      }
    ]
  }));
  protected entryResource = this.historicalDataService.entry(this.entryId);
  protected meshResource = this.historicalDataService.mesh(this.meshParams);
  protected isNew = computed(() => !this.entryResource.hasValue());
  protected schema = inject(AdminSchemaService).allTypes();
  protected backendErrors: WritableSignal<ApiErrorDTO[]> = signal([]);
  protected selectedElements: WritableSignal<Array<EntryDTO | RelationDTO>> = signal([]);

  // Derived Signals
  protected currentEntryTypeKey = computed(() => {
    const labels = this.entry().labels;
    return labels && labels.length > 0 ? labels[0] : null;
  });
  protected selectedType = computed(() => {
    const selectedTypeKey = this.currentEntryTypeKey();
    return this.schema.value()?.find(type => type.key === selectedTypeKey) ?? null;
  });

  // Form & controls
  protected typeForm?: FormGroup;
  protected form: Signal<FormGroup>;

  // Init
  constructor() {
    this.faLib.addIconPacks(fas);

    this.typeForm = this.fb.group(
      {
        type: [null,
          [
            Validators.required,
          ],
        ],
      }
    );
    this.form = computed(() => {
      const type = this.selectedType();
      return this.entryAttributeFormService.generateFormGroup(type, this.isNew(), this.entry().elementId);
    });

    effect(() => {
      const entry = this.entryResource.value();
      if (!!entry) {
        this.entry.set(entry);
      }
    });

    effect(() => {
      const entry = this.entry();
      this.form().patchValue(entry.attributes);
    });
  }

  // Methods
  protected save(returnAfterSave: boolean = false) {
    // The entry signal is only updated on success: it rebuilds the form
    const changedEntry = EntryFormMapper.toEntry(this.entry(), this.form().getRawValue(), this.selectedType());
    firstValueFrom(this.adminDataService.save(changedEntry)).then(
      (entry) => {
        this.backendErrors.set([]);
        this.entry.set(entry);
        if (returnAfterSave) {
          this.back();
        }
      },
      (err) => {
        this.backendErrors.set(err.error?.errors ?? []);
      }
    );
  }

  protected async cancel(): Promise<void> {
    const confirmed = await this.adminConfirmService.confirm(
      'Confirm Cancel Edit',
      'Do you want to cancel editing this entry and leave without saving?'
    );
    if (confirmed) {
      this.back();
    }
  }

  protected back(): void {
    this.router.navigate(['..'], { relativeTo: this.route })
  }

  protected async delete(): Promise<void> {
    const entry = this.entry();
    const key = entry.attributes['key'];
    const confirmed = await this.adminConfirmService.confirm(
      `Confirm Delete ${key}`,
      `Do you want to delete data entry ${key}, including its relations?`
    );
    if (!confirmed) {
      return;
    }
    this.adminDataService.delete(entry).subscribe({
      next: () => this.back(),
      error: () => {
        // The service has notified about the error; stay on the page
      }
    });
  }

  protected updateType(): void {
    const typeKey = this.typeForm?.getRawValue().type;
    if (!typeKey) {
      return;
    }
    this.entry.set(EntryFormMapper.changeType(this.entry(), this.form().getRawValue(), this.selectedType(), typeKey));
  }

}
