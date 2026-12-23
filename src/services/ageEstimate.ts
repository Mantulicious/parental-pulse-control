export const MAX_AGE = 17

export const isChildAge = (age: number) => Number.isInteger(age) && age >= 1 && age <= MAX_AGE

/**
 * Estimated maximum heart rate (208 - 0.7 x age). A starting suggestion the parent can change,
 * not a safety limit.
 */
export const suggestMaxBpm = (age: number) => (isChildAge(age) ? Math.round(208 - 0.7 * age) : null)
