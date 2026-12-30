import { TestBed } from '@angular/core/testing';
import { NetworkGraphComponent } from './network-graph.component';

describe('NetworkGraphComponent', () => {

  it('links refer to an existing arrowhead marker', () => {
    const fixture = TestBed.createComponent(NetworkGraphComponent);
    fixture.componentRef.setInput('typeColorMap', { Person: '#ffffff' });
    fixture.componentRef.setInput('graphData', {
      nodes: ['a', 'b'].map(id => ({ id, label: id, type: 'Person', properties: {} })),
      links: [{ id: 'ab', type: 'child of', source: 'a', target: 'b' }]
    });
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    const markerId = element.querySelector('line')?.getAttribute('marker-end')?.match(/^url\(#(.+)\)$/)?.[1];
    expect(markerId).toBeTruthy();
    expect(element.querySelector('marker')?.id).toBe(markerId);
    fixture.destroy();
  });

});
