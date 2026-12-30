import { EntryDTO } from 'src/app/common/model/data/response/entry.dto';
import { SchemaAttributeAO } from 'src/app/common/model/schema/admin/attribute.ao';
import { SchemaTypeAO } from 'src/app/common/model/schema/admin/type.ao';

/** Maps the values of the entry form to entries. Never changes the entry passed in. */
export class EntryFormMapper {

  /** The entry with all form values of its type, i.e. default and type-specific attributes. */
  public static toEntry(entry: EntryDTO, formValues: Record<string, any>, type: SchemaTypeAO | null): EntryDTO {
    const definitions = [...(type?.defaultAttributes ?? []), ...(type?.attributes ?? [])];
    return {
      ...entry,
      attributes: { ...entry.attributes, ...this.pick(formValues, definitions) }
    };
  }

  /** The entry with another type. Only the default attributes are kept, since every type has them. */
  public static changeType(
    entry: EntryDTO, formValues: Record<string, any>, previousType: SchemaTypeAO | null, typeKey: string
  ): EntryDTO {
    return {
      ...entry,
      labels: [typeKey],
      attributes: this.pick(formValues, previousType?.defaultAttributes ?? [])
    };
  }

  private static pick(formValues: Record<string, any>, definitions: SchemaAttributeAO[]): Record<string, any> {
    const keys = definitions.map(definition => definition.key!);
    return Object.fromEntries(Object.entries(formValues).filter(([key]) => keys.includes(key)));
  }

}
