import { parseValueRange } from './value-range.function';

describe('parseValueRange', () => {

  it.each([
    ['3-10', { min: 3, max: 10 }],
    ['-500--44', { min: -500, max: -44 }],
    ['-500-100', { min: -500, max: 100 }],
    ['0-1.5', { min: 0, max: 1.5 }],
    ['3-', { min: 3 }],
    ['-44-', { min: -44 }],
    ['-100', { max: 100 }],
    ['--44', { max: -44 }],
  ])('parses "%s"', (valueRange, expected) => {
    expect(parseValueRange(valueRange)).toEqual(expected);
  });

  it.each([null, undefined, '', '-', 'abc', '1-2-3'])('sets no limits for %s', valueRange => {
    expect(parseValueRange(valueRange)).toEqual({});
  });

});
