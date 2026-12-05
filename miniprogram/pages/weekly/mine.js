const auth = require('../../utils/auth')
const pager = require('../../utils/pager')
const fmt = require('../../utils/format')

const TABS = [
  { key: '', text: '全部' },
  { key: 'DRAFT', text: '草稿' },
  { key: 'SUBMITTED', text: '已提交' },
  { key: 'REVIEWED', text: '已审核' }
]

const STATUS_TYPE = {
  DRAFT: 'info',
  SUBMITTED: 'primary',
  REVIEWED: 'success',
  REJECTED: 'danger'
}

Page(Object.assign(pager.methods({
  url: '/weekly/mine',
  params() {
    return { status: this.data.status, weekNo: this.data.weekNo }
  },
  map(rows) {
    return rows.map((w) => {
      const item = Object.assign({}, w)
      item.statusType = STATUS_TYPE[w.status] || 'info'
      item.statusText = w.statusText || '未知'
      item.timeText = fmt.shortTime(w.submitTime || w.createTime)
      item.open = false
      return item
    })
  }
}), {
  data: pager.data({
    tabs: TABS,
    status: '',
    weekNo: ''
  }),

  onLoad(query) {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    const weekNo = (query && query.weekNo) || ''
    this.setData({ weekNo: weekNo })
    this.fetchList(true)
  },

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    // 从电脑端提交后再回来看，状态要能刷新
    if (this.data.loaded) {
      this.fetchList(true)
    }
  },

  onTab(e) {
    const key = e.currentTarget.dataset.key || ''
    if (key === this.data.status) {
      return
    }
    this.setData({ status: key, list: [], page: 1, hasMore: true })
    this.fetchList(true)
  },

  clearWeek() {
    this.setData({ weekNo: '' })
    this.resetList()
  },

  onToggle(e) {
    const id = e.currentTarget.dataset.id
    const list = this.data.list.map((w) => {
      if (w.id === id) {
        w.open = !w.open
      }
      return w
    })
    this.setData({ list: list })
  }
}))
