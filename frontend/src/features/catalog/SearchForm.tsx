import { useState, type SubmitEvent } from 'react'
import { useCities } from '../../api/catalog.ts'
import { CATEGORY_LABELS, EVENT_CATEGORIES, isEventCategory } from '../../api/types.ts'
import { SelectField, TextField } from '../../components/fields.tsx'
import { formText } from '../../lib/forms.ts'
import { hasFilters, type CatalogFilters } from './filters.ts'

interface SearchFormProps {
  /** Фильтры из адреса. Форма сама их не меняет: значения в полях — черновик до нажатия Search. */
  initial: CatalogFilters
  onSearch: (filters: CatalogFilters) => void
  onClear: () => void
}

/**
 * Поиск по кнопке, а не на каждую букву: поля — обычные неуправляемые input, их значения читаются при отправке.
 * Когда адрес меняется («Назад», Clear filters), страница пересоздаёт форму через key, и поля берут новые значения.
 */
export function SearchForm({ initial, onSearch, onClear }: SearchFormProps) {
  const cities = useCities()
  const [dateError, setDateError] = useState<string>()

  // Город из адреса, которого нет в списке (опечатка в ссылке, события там закончились), остаётся в выборе,
  // иначе поле показало бы Any city, а фильтр при этом действовал.
  const cityOptions = cities.data ?? []
  const options = initial.city && !cityOptions.includes(initial.city) ? [initial.city, ...cityOptions] : cityOptions

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const category = formText(data, 'category')
    const next: CatalogFilters = {
      q: formText(data, 'q').trim(),
      city: formText(data, 'city'),
      category: isEventCategory(category) ? category : '',
      from: formText(data, 'from'),
      to: formText(data, 'to'),
    }
    // Даты в формате YYYY-MM-DD сравниваются как строки.
    if (next.from && next.to && next.to < next.from) {
      setDateError('The end date must not be earlier than the start date.')
      return
    }
    setDateError(undefined)
    onSearch(next)
  }

  return (
    <form
      role="search"
      onSubmit={handleSubmit}
      noValidate
      className="grid gap-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-6"
    >
      <TextField
        label="Search"
        name="q"
        type="search"
        placeholder="Event title"
        defaultValue={initial.q}
        className="sm:col-span-2"
      />
      <SelectField label="City" name="city" defaultValue={initial.city}>
        <option value="">Any city</option>
        {options.map((city) => (
          <option key={city} value={city}>
            {city}
          </option>
        ))}
      </SelectField>
      <SelectField label="Category" name="category" defaultValue={initial.category}>
        <option value="">Any category</option>
        {EVENT_CATEGORIES.map((category) => (
          <option key={category} value={category}>
            {CATEGORY_LABELS[category]}
          </option>
        ))}
      </SelectField>
      <TextField label="From" name="from" type="date" defaultValue={initial.from} />
      <TextField label="To" name="to" type="date" defaultValue={initial.to} error={dateError} />
      <div className="flex items-center gap-4 sm:col-span-2 lg:col-span-6">
        <button
          type="submit"
          className="rounded-md bg-slate-900 px-5 py-2 font-medium text-white hover:bg-slate-700"
        >
          Search
        </button>
        {hasFilters(initial) && (
          <button type="button" onClick={onClear} className="text-sm text-slate-600 underline hover:text-slate-900">
            Clear filters
          </button>
        )}
      </div>
    </form>
  )
}
