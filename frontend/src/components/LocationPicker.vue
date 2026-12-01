<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Check, ChevronLeft, ChevronRight, MapPin, Search, X } from 'lucide-vue-next'
import {
  findLocation,
  listCities,
  listDistricts,
  listProvinces,
  type LocationSelection,
  type RegionOption,
} from '../lib/regions'

const props = defineProps<{
  open: boolean
  selection: LocationSelection
}>()

const emit = defineEmits<{
  close: []
  select: [selection: LocationSelection]
}>()

type Level = 'province' | 'city' | 'district'

const level = ref<Level>('province')
const draftProvince = ref<RegionOption | null>(null)
const draftCity = ref<RegionOption | null>(null)
const keyword = ref('')

watch(
  () => props.open,
  (open) => {
    if (!open) return
    const current = findLocation(props.selection.cityCode, props.selection.districtName)
      ?? findLocation(props.selection.cityCode)
    draftProvince.value = listProvinces().find((item) => item.code === current?.provinceCode)
      ?? null
    draftCity.value = draftProvince.value
      ? listCities(draftProvince.value.code).find((item) => item.code === props.selection.cityCode)
        ?? null
      : null
    level.value = 'province'
    keyword.value = ''
  },
)

const options = computed<RegionOption[]>(() => {
  if (level.value === 'province') return listProvinces()
  if (level.value === 'city' && draftProvince.value) {
    return listCities(draftProvince.value.code)
  }
  if (level.value === 'district' && draftCity.value) {
    return [
      { code: '', name: '全城' },
      ...listDistricts(draftCity.value.code),
    ]
  }
  return []
})

const visibleOptions = computed(() => {
  const search = keyword.value.trim()
  if (!search) return options.value
  return options.value.filter((item) => item.name.includes(search))
})

const heading = computed(() =>
  level.value === 'province'
    ? '选择省份'
    : level.value === 'city'
      ? '选择城市'
      : '选择区县',
)
const cityCrumb = computed(() => {
  if (!draftCity.value) return '城市'
  if (draftCity.value.name !== draftProvince.value?.name) return draftCity.value.name
  return ['110000', '120000', '310000', '500000'].includes(draftCity.value.code)
    ? '市辖区'
    : '地区'
})

function goToProvince() {
  level.value = 'province'
  keyword.value = ''
}

function goToCity() {
  if (!draftProvince.value) return
  level.value = 'city'
  keyword.value = ''
}

function chooseProvince(option: RegionOption) {
  draftProvince.value = option
  draftCity.value = null
  const cities = listCities(option.code)
  if (cities.length === 1) {
    chooseCity(cities[0])
    return
  }
  level.value = 'city'
  keyword.value = ''
}

function chooseCity(option: RegionOption) {
  draftCity.value = option
  if (!listDistricts(option.code).length) {
    applySelection('')
    return
  }
  level.value = 'district'
  keyword.value = ''
}

function chooseOption(option: RegionOption) {
  if (level.value === 'province') {
    chooseProvince(option)
  } else if (level.value === 'city') {
    chooseCity(option)
  } else {
    applySelection(option.name === '全城' ? '' : option.name)
  }
}

function applySelection(districtName: string) {
  if (!draftProvince.value || !draftCity.value) return
  const district = listDistricts(draftCity.value.code)
    .find((item) => item.name === districtName)
  emit('select', {
    provinceCode: draftProvince.value.code,
    provinceName: draftProvince.value.name,
    cityCode: draftCity.value.code,
    cityName: draftCity.value.name,
    districtCode: district?.code,
    districtName: district?.name ?? '',
  })
}
</script>

<template>
  <Teleport to="body">
    <Transition name="location-modal">
      <div
        v-if="open"
        class="location-modal-backdrop"
        @click.self="emit('close')"
      >
        <section
          class="location-modal"
          role="dialog"
          aria-modal="true"
          aria-label="选择观影地区"
        >
          <header class="location-modal-head">
            <div>
              <span class="location-modal-eyebrow"><MapPin :size="14" /> 全国影院</span>
              <h2>{{ heading }}</h2>
            </div>
            <button class="icon-btn" aria-label="关闭地区选择" @click="emit('close')">
              <X :size="19" />
            </button>
          </header>

          <nav class="location-breadcrumb" aria-label="地区层级">
            <button
              :class="{ active: level === 'province' }"
              @click="goToProvince"
            >
              {{ draftProvince?.name || '省份' }}
            </button>
            <ChevronRight :size="13" />
            <button
              :disabled="!draftProvince"
              :class="{ active: level === 'city' }"
              @click="goToCity"
            >
              {{ cityCrumb }}
            </button>
            <ChevronRight :size="13" />
            <span>
              {{ level === 'district' ? '选择区县' : selection.districtName || '全城' }}
            </span>
          </nav>

          <label class="location-search">
            <Search :size="16" />
            <input
              v-model.trim="keyword"
              :placeholder="`搜索${level === 'province' ? '省份' : level === 'city' ? '城市' : '区县'}`"
              :aria-label="`搜索${level === 'province' ? '省份' : level === 'city' ? '城市' : '区县'}`"
            />
          </label>

          <div class="location-list" role="list">
            <button
              v-for="option in visibleOptions"
              :key="`${level}-${option.code}-${option.name}`"
              class="location-option"
              :class="{
                active:
                  (level === 'province' && option.code === draftProvince?.code)
                  || (level === 'city' && option.code === draftCity?.code)
                  || (level === 'district'
                    && (option.code === selection.districtCode
                      || (!option.code && !selection.districtName))),
              }"
              :data-code="option.code || 'all'"
              :data-level="level"
              role="listitem"
              @click="chooseOption(option)"
            >
              <span>{{ option.name }}</span>
              <Check v-if="level === 'province' && option.code === draftProvince?.code" :size="16" />
              <Check v-else-if="level === 'city' && option.code === draftCity?.code" :size="16" />
              <Check
                v-else-if="level === 'district'
                  && (option.code === selection.districtCode
                    || (!option.code && !selection.districtName))"
                :size="16"
              />
              <ChevronRight v-else :size="15" />
            </button>
            <div v-if="!visibleOptions.length" class="location-empty">
              没有找到匹配的地区
            </div>
          </div>

          <footer class="location-modal-foot">
            <button
              v-if="level !== 'province'"
              class="location-back"
              @click="level === 'district' ? goToCity() : goToProvince()"
            >
              <ChevronLeft :size="15" />
              返回上一级
            </button>
            <span>{{ visibleOptions.length }} 个地区</span>
          </footer>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
