import assert from 'node:assert/strict'
import { beforeEach, test } from 'node:test'
import { useCartStore } from '../apps/web/src/store/cart.store.ts'

const morning = { itemType: 'COURSE', id: 'morning', courseTemplateId: 'arabic', title: 'Arabic morning', slug: 'arabic-morning', priceBdt: 100 }
const evening = { ...morning, id: 'evening', title: 'Arabic evening', slug: 'arabic-evening' }
const other = { ...morning, id: 'tajweed', courseTemplateId: 'tajweed' }
const program = { itemType: 'COLLECTION', id: 'arabic', title: 'Program', slug: 'program', priceBdt: 300 }
const store = () => useCartStore.getState()
beforeEach(() => store().clear())

test('selecting a sibling offering replaces the previous selection and preserves other courses', () => {
  store().addItem(program)
  store().toggleCourse(other)
  store().toggleCourse(morning)
  store().toggleCourse(evening)
  assert.deepEqual(store().items, [program, other, evening])
})

test('clicking the selected offering removes it without removing another course or program', () => {
  store().addItem(program)
  store().toggleCourse(other)
  store().toggleCourse(morning)
  store().toggleCourse(morning)
  assert.deepEqual(store().items, [program, other])
})

test('the ordinary add action also prevents siblings with a known course definition', () => {
  store().addItem(morning)
  store().addItem(evening)
  assert.deepEqual(store().items, [evening])
})

test('selecting an offering replaces legacy cart entries that lack a course definition', () => {
  const { courseTemplateId, ...legacy } = morning
  store().addItem(legacy)
  store().toggleCourse(evening, ['morning', 'evening'])
  assert.deepEqual(store().items, [evening])
})

test('deselecting a course clears duplicate legacy siblings together', () => {
  const { courseTemplateId, ...legacy } = morning
  store().addItem(legacy)
  store().addItem({ ...legacy, id: 'evening' })
  store().toggleCourse(morning, ['morning', 'evening'])
  assert.deepEqual(store().items, [])
})
