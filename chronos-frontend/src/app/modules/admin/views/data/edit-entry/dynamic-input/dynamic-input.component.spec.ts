import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { of } from 'rxjs';
import { ApiErrorDTO } from 'src/app/common/model/error-response.dto';
import { SchemaAttributeTypeDTO } from 'src/app/common/model/schema/attribute-type.dto';
import { AdminWikiArticlesClient } from 'src/app/modules/admin/clients/admin-wiki-article.client';
import { WikiArticlesClient } from 'src/app/modules/public/clients/wiki-article.client';
import { DynamicInputComponent } from './dynamic-input.component';

describe('DynamicInputComponent', () => {

  async function render(type: SchemaAttributeTypeDTO, disabled: boolean, backendErrors: ApiErrorDTO[] = []): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        { provide: AdminWikiArticlesClient, useValue: {} },
        { provide: WikiArticlesClient, useValue: new Proxy({}, { get: () => () => of(undefined) }) },
      ]
    });
    const fixture = TestBed.createComponent(DynamicInputComponent);
    fixture.componentRef.setInput('attribute', { key: 'attr', type });
    fixture.componentRef.setInput('form', new FormGroup({ attr: new FormControl({ value: null, disabled }) }));
    fixture.componentRef.setInput('backendErrors', backendErrors);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  const inputTypes = [
    SchemaAttributeTypeDTO.STRING,
    SchemaAttributeTypeDTO.NUMBER,
    SchemaAttributeTypeDTO.DATENOTATION,
    SchemaAttributeTypeDTO.WIKIQID,
  ];

  it.each(inputTypes)('disables all inputs of a disabled %s control and their box', async type => {
    const element = await render(type, true);
    const inputs = Array.from(element.querySelectorAll('input'));
    expect(inputs.length).toBeGreaterThan(0);
    expect(inputs.every(input => input.matches(':disabled'))).toBe(true);
    // Bootstrap's disabled style applies to the element with .form-control, which may wrap the inputs
    expect(element.querySelector('.form-control')?.matches(':disabled')).toBe(true);
  });

  it.each(inputTypes)('leaves the inputs of an enabled %s control editable', async type => {
    const inputs = Array.from((await render(type, false)).querySelectorAll('input'));
    expect(inputs.some(input => input.matches(':disabled'))).toBe(false);
  });

  it.each(inputTypes)('shows backend errors of a %s attribute', async type => {
    const error = { field: 'attr', constraint: 'X', message: 'backend message', arguments: { min: 0, max: 0 } };
    const element = await render(type, false, [error]);
    // Bootstrap only displays the feedback next to an invalid sibling
    expect(element.querySelector('.is-invalid ~ .invalid-feedback')?.textContent).toContain('backend message');
  });

});
