const api = require('../../utils/request')
const auth = require('../../utils/auth')
const pager = require('../../utils/pager')
const fmt = require('../../utils/format')

Page(Object.assign({
  data: pager.data({
    keyword: '',
    projectId: '',
    inputValue: ''
  }),

  onLoad(options) {
    // 从项目详情进入时带 projectId，只列该项目的文档
    if (options && options.projectId) {
      this.setData({ projectId: options.projectId })
    }
  },

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    this.fetchList(true)
  },

  onInput(e) {
    this.setData({ inputValue: e.detail.value })
  },

  onSearch() {
    this.setData({ keyword: (this.data.inputValue || '').trim() })
    this.fetchList(true)
  },

  onClear() {
    this.setData({ keyword: '', inputValue: '' })
    this.fetchList(true)
  },

  toDetail(e) {
    wx.navigateTo({ url: '/pages/doc/detail?id=' + e.currentTarget.dataset.id })
  },

  onPullDownRefresh() {
    this.fetchList(true)
      .then(() => wx.stopPullDownRefresh())
      .catch(() => wx.stopPullDownRefresh())
  }
}, pager.methods({
  url: '/docs',
  params() {
    return { keyword: this.data.keyword, projectId: this.data.projectId }
  },
  map(rows) {
    return rows.map((d) => {
      const item = Object.assign({}, d)
      item.timeText = fmt.shortTime(d.createTime)
      item.extText = (d.ext || 'FILE').toUpperCase()
      item.visText = d.visibility === 'PUBLIC' ? '公开' : (d.visibility === 'PROJECT' ? '项目成员' : '指定人员')
      item.versionText = d.version > 1 ? 'V' + d.version : ''
      return item
    })
  }
})))
