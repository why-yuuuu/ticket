import areaData from 'china-area-data/v5/data.json'

export interface RegionOption {
  code: string
  name: string
}

export interface LocationSelection {
  provinceCode: string
  provinceName: string
  cityCode: string
  cityName: string
  districtCode?: string
  districtName: string
}

const data = areaData as Record<string, Record<string, string>>
const municipalityCodes = new Set(['110000', '120000', '310000', '500000'])
const singleCityProvinceCodes = new Set(['810000', '820000'])

export const DEFAULT_LOCATION: LocationSelection = {
  provinceCode: '310000',
  provinceName: '上海市',
  cityCode: '310000',
  cityName: '上海市',
  districtName: '',
}

function optionsOf(record: Record<string, string> | undefined): RegionOption[] {
  return Object.entries(record ?? {})
    .map(([code, name]) => ({ code, name }))
    .sort((left, right) => left.code.localeCompare(right.code))
}

export function listProvinces(): RegionOption[] {
  return optionsOf(data['86'])
}

export function listCities(provinceCode: string): RegionOption[] {
  const province = listProvinces().find((item) => item.code === provinceCode)
  if (!province) return []
  if (municipalityCodes.has(provinceCode) || singleCityProvinceCodes.has(provinceCode)) {
    return [{ code: provinceCode, name: province.name }]
  }
  return optionsOf(data[provinceCode])
}

export function listDistricts(cityCode: string): RegionOption[] {
  if (municipalityCodes.has(cityCode)) {
    const municipalDistrictCode = Object.keys(data[cityCode] ?? {})[0]
    return optionsOf(municipalDistrictCode ? data[municipalDistrictCode] : undefined)
  }
  return optionsOf(data[cityCode])
}

export function findLocation(
  cityCode: string,
  districtName = '',
): LocationSelection | null {
  for (const province of listProvinces()) {
    const city = listCities(province.code).find((item) => item.code === cityCode)
    if (city) {
      const district = listDistricts(city.code).find((item) => item.name === districtName)
      return {
        provinceCode: province.code,
        provinceName: province.name,
        cityCode: city.code,
        cityName: city.name,
        districtCode: district?.code,
        districtName: district?.name ?? '',
      }
    }
  }
  return null
}

export function normalizeLocation(
  candidate: Partial<LocationSelection> | null | undefined,
): LocationSelection {
  if (!candidate?.cityCode) return { ...DEFAULT_LOCATION }
  return findLocation(candidate.cityCode, candidate.districtName) ?? { ...DEFAULT_LOCATION }
}
