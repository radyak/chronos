import { EntryDTO } from 'src/app/common/model/data/response/entry.dto';
import { SchemaTypeAO } from 'src/app/common/model/schema/admin/type.ao';
import { EntryFormMapper } from './entry-form.mapper';

describe('EntryFormMapper', () => {

  const person: SchemaTypeAO = {
    key: 'Person',
    defaultAttributes: [{ key: 'key' }],
    attributes: [{ key: 'height' }, { key: 'gender' }]
  };
  const entry: EntryDTO = {
    elementId: '4:1',
    labels: ['Person'],
    attributes: { key: 'nero', height: 170, gender: 'male', legacy: 'x' }
  };

  it('takes default and type-specific attributes from the form', () => {
    const result = EntryFormMapper.toEntry(entry, { key: 'nero-2', height: 180, gender: null }, person);

    expect(result).toEqual({
      ...entry,
      attributes: { key: 'nero-2', height: 180, gender: null, legacy: 'x' }
    });
    expect(entry.attributes['height']).toBe(170);
  });

  it('ignores form values that the type does not define', () => {
    expect(EntryFormMapper.toEntry(entry, { other: 1 }, person).attributes).not.toHaveProperty('other');
  });

  it('keeps only the default attributes when the type changes', () => {
    const result = EntryFormMapper.changeType(entry, { key: 'nero', height: 180 }, person, 'Territory');

    expect(result.labels).toEqual(['Territory']);
    expect(result.attributes).toEqual({ key: 'nero' });
  });

});
