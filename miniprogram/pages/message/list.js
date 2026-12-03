const api = require('../../utils/request')
const auth = require('../../utils/auth')
const pager = require('../../utils/pager')
const fmt = require('../../utils/format')

const TABS = [
  { key: 'all', text: '全部' },
  { key: 'unread', text: '未读' }
]

/** 提醒类型 → 标签文案/配色 */
function typeOf(t) {
  if (t === 'APPROVAL') {
    return { text: '审批', type: 'primary' }
  }
  if (t === 'WEEKLY') {
    return { text: '周报', type: 'warn' }
  }
  if (t === 'MEETING') {
    return { text: '会议', type: 'success' }
  }
  return { text: '提醒', type: 'default' }
}

/**
 * 后端 target_url 存的是 PC 的相对路径（PC 的「去处理」要用它），
 * 小程序这边按资源前缀翻成自己的页面，取不到 id 就落到列表页。
 */
function toMiniPath(url) {
  if (!url || url.charAt(0) !== '/') {
    return ''
  }
  const q = url.indexOf('?') >= 0 ? url.split('?')[1] : ''
  const m = /(?:^|&)id=([^&]+)/.exec(q)
  const id = m ? m[1] : ''
  if (url.indexOf('/approval') === 0) {
    return id ? '/pages/approval/detail?id=' + id : '/pages/approval/list'
  }
  if (url.indexOf('/fine') === 0) {
    return id ? '/pages/fine/detail?id=' + id : '/pages/fine/list'
  }
  if (url.indexOf('/task') === 0) {
    return id ? '/pages/task/detail?id=' + id : '/pages/task/list'
  }
  if (url.indexOf('/project') === 0) {
    return id ? '/pages/project/detail?id=' + id : '/pages/project/list'
  }
  if (url.indexOf('/notice') === 0) {
    return id ? '/pages/notice/detail?id=' + id : '/pages/notice/list'
  }
  if (url.indexOf('/weekly') === 0) {
    const wk = /(?:^|&)weekNo=([^&]+)/.exec(q)
    const weekNo = wk ? wk[1] : ''
    // 催交汇总指向统计页；待提交提醒落到「我的周报」，都是本人视角
    if (url.indexOf('action=stat') > -1) {
      return '/pages/weekly/stat' + (weekNo ? '?weekNo=' + weekNo : '')
    }
    return '/pages/weekly/mine' + (weekNo ? '?weekNo=' + weekNo : '')
  }
  return ''
}

/** 目标可能是 tabBar 页面，navigateTo 会失败，得换成 switchTab */
function go(url) {
  const tabs = ['/pages/project/list', '/pages/task/list', '/pages/approval/list', '/pages/mine/index']
  if (tabs.indexOf(url) >= 0) {
    wx.switchTab({ url: url })
    return
  }
  wx.navigateTo({ url: url })
}

const page = Object.assign({
  data: pager.data({
    tabs: TABS,
    tab: 'all',
    unread: 0
  }),

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    this.refresh()
  },

  /** 拉第一页，并把未读数取回来（pager 会把原响应挂在 this.last 上） */
  refresh() {
    return this.fetchList(true).then(() => {
      const res = this.last || {}
      this.setData({ unread: Number(res.unread || 0) })
    })
  },

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab
    if (tab === this.data.tab) {
      return
    }
    this.setData({ tab: tab, list: [], page: 1, hasMore: true })
    this.refresh()
  },

  /** 点一条：先标已读，再按 targetUrl 跳转；跳不动就只标已读 */
  onTap(e) {
    const item = this.data.list[e.currentTarget.dataset.index]
    if (!item) {
      return
    }
    if (item.readFlag === '0') {
      api.post('/reminds/' + item.id + '/read', {}, { silent: true })
        .then((res) => {
          item.readFlag = '1'
          const unread = res && typeof res.unread === 'number' ? res.unread : Math.max(0, this.data.unread - 1)
          this.setData({
            ['list[' + e.currentTarget.dataset.index + ']']: item,
            unread: unread
          })
        })
        .catch(() => null)
    }

    const path = item.miniPath
    if (!path) {
      wx.showToast({ title: '该提醒在电脑端处理', icon: 'none' })
      return
    }
    go(path)
  },

  readAll() {
    if (this.data.unread === 0) {
      return
    }
    api.post('/reminds/readAll', {}, { loading: true })
      .then(() => {
        wx.showToast({ title: '已全部标记为已读', icon: 'none' })
        this.setData({ unread: 0, list: [], page: 1, hasMore: true })
        this.refresh()
      })
      .catch(() => null)
  }
}, pager.methods({
  url: '/reminds',
  params() {
    return this.data.tab === 'unread' ? { onlyUnread: 1 } : {}
  },
  map(rows) {
    return rows.map((r) => {
      const item = Object.assign({}, r)
      const t = typeOf(r.type)
      item.typeText = t.text
      item.typeType = t.type
      item.timeText = fmt.shortTime(r.createTime)
      item.miniPath = toMiniPath(r.targetUrl)
      return item
    })
  }
}))

// pager 自带的下拉刷新只重拉列表，不会带回未读数，这里覆盖一次
page.onPullDownRefresh = function () {
  this.refresh().then(() => wx.stopPullDownRefresh())
}

Page(page)
