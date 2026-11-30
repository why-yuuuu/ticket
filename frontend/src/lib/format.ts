import dayjs from 'dayjs'

export function money(cents: number | undefined | null) {
  if (cents == null) return '--'
  return `¥${(cents / 100).toFixed(cents % 100 === 0 ? 0 : 2)}`
}

export function time(value: string) {
  return dayjs(value).format('HH:mm')
}

export function dateLabel(value: string) {
  return dayjs(value).format('M月D日 ddd')
}

export function fullDateTime(value: string) {
  return dayjs(value).format('M月D日 ddd HH:mm')
}

export function shortDate(value: string) {
  return dayjs(value).format('MM.DD')
}

export function localDate(value: Date) {
  return dayjs(value).format('YYYY-MM-DD')
}

export function minutes(value: number) {
  return `${Math.floor(value / 60)}小时${value % 60 ? `${value % 60}分` : ''}`
}

export const orderStatusText: Record<string, string> = {
  PENDING_PAYMENT: '待支付',
  PAID: '已支付',
  TICKET_ISSUED: '已出票',
  USED: '已核销',
  CLOSED: '已关闭',
  REFUNDING: '退款中',
  REFUNDED: '已退款',
}
