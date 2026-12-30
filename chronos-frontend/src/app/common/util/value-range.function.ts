export interface ValueRange {
  min?: number;
  max?: number;
}

const NUMBER = '-?\\d+(?:\\.\\d+)?';
const VALUE_RANGE_PATTERN = new RegExp(`^\\s*(${NUMBER})?\\s*-\\s*(${NUMBER})?\\s*$`);

/**
 * Parses an attribute's value range `<min>-<max>`. Both limits are optional and may be negative, e.g. `3-10`,
 * `-500--44`, `-44-` (min only) or `-100` (max only). Anything else sets no limits.
 */
export function parseValueRange(valueRange?: string | null): ValueRange {
  const [, min, max] = VALUE_RANGE_PATTERN.exec(valueRange ?? '') ?? [];
  return {
    ...(min !== undefined && { min: Number(min) }),
    ...(max !== undefined && { max: Number(max) }),
  };
}
