const api = require('../../utils/request')
const auth = require('../../utils/auth')
const toast = require('../../utils/toast')

Page({
  data: {
    weekNo: '',
    weeks: [],
    weekIndex: 0,
    summary: { due: 0, done: 0, missing: 0, rate: 100 },
    projects: [],
    loading: true,
    loaded: false,
    error: ''
  },

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true, error: '' })
    const query = this.data.weekNo ? { weekNo: this.data.weekNo } : {}
    return api.get('/weekly/stat', query, { silent: true })
      .then((d) => {
        const weeks = (d && d.weeks) || []
        let idx = weeks.indexOf(d && d.weekNo)
        if (idx < 0) {
          idx = 0
        }
        this.setData({
          weekNo: (d && d.weekNo) || '',
          weeks: weeks,
          weekIndex: idx,
          summary: (d && d.summary) || { due: 0, done: 0, missing: 0, rate: 100 },
          projects: (d && d.projects) || [],
          loading: false,
          loaded: true
        })
      })
      .catch((err) => {
        this.setData({ loading: false, loaded: true, error: err.message })
      })
  },

  onWeek(e) {
    const idx = Number(e.detail.value)
    if (idx === this.data.weekIndex) {
      return
    }
    this.setData({ weekIndex: idx, weekNo: this.data.weeks[idx] })
    this.load()
  },

  onRemindOne(e) {
    this.remind(e.currentTarget.dataset.id,
      '给本项目未交成员发催交提醒？站内消息与企业微信各一条。')
  },

  onRemindAll() {
    this.remind('', '给所有未交成员发催交提醒？站内消息与企业微信各一条。')
  },

  remind(projectId, tip) {
    toast.confirm(tip, { title: '周报催交', confirmText: '发送', danger: false })
      .then((ok) => {
        if (!ok) {
          return
        }
        api.post('/weekly/remind',
          { weekNo: this.data.weekNo, projectId: projectId || '' },
          { loading: true })
          .then((r) => {
            const sent = (r && r.sent) || 0
            toast.success(sent > 0 ? ('已发送 ' + sent + ' 条提醒') : '今日已催交过，未重复发送')
            this.load()
          })
          .catch(() => null)
      })
  }
})
