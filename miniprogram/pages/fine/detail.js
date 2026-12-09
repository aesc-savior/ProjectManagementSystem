const api = require('../../utils/request')
const auth = require('../../utils/auth')
const fmt = require('../../utils/format')
const toast = require('../../utils/toast')
const config = require('../../utils/config')

Page({
  data: {
    id: '',
    fine: null,
    canPay: false,
    canReduce: false,
    paying: false,
    reduceOpen: false,
    reduceAmount: '',
    reduceReason: '',
    submitting: false,
    perDay: config.getFinePerDay(),
    loading: true,
    error: ''
  },

  onLoad(options) {
    this.setData({ id: options.id || '' })
  },

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    this.setData({ perDay: config.getFinePerDay() })
    this.load()
  },

  load() {
    if (!this.data.id) {
      this.setData({ loading: false, error: '缺少罚款单编号' })
      return Promise.resolve()
    }
    return api.get('/fines/' + this.data.id, {}, { silent: true })
      .then((data) => {
        const f = data.fine || {}
        f.statusText = fmt.label('fine', f.status)
        f.statusType = fmt.type('fine', f.status)
        // 有减免时按应缴金额展示，原额和减免额放在下面一行说明
        const net = f.netAmount !== undefined && f.netAmount !== null ? f.netAmount : f.amount
        f.amountText = fmt.money(net)
        f.reduceAmount = f.reduceAmount || 0
        f.reduceApply = f.reduceApply || 0
        f.reduced = f.reduceAmount > 0
        f.originText = fmt.money(f.amount)
        f.reduceText = fmt.money(f.reduceAmount)
        const me = auth.currentUser() || {}
        // 减免申请：未缴 + 本人 + 没有在途申请时才给入口
        const mine = String(f.userId || '') === String(me.userId || '')
        this.setData({
          fine: f,
          canPay: f.status === 'UNPAID',
          canReduce: f.status === 'UNPAID' && mine && !f.reduceApply,
          loading: false,
          error: ''
        })
      })
      .catch((err) => this.setData({ loading: false, error: err.message }))
  },

  onReduceOpen() {
    this.setData({ reduceOpen: true })
  },

  onReduceCancel() {
    this.setData({ reduceOpen: false, reduceAmount: '', reduceReason: '' })
  },

  onAmountInput(e) {
    this.setData({ reduceAmount: e.detail.value })
  },

  onReasonInput(e) {
    this.setData({ reduceReason: e.detail.value })
  },

  onReduceSubmit() {
    if (this.data.submitting) {
      return
    }
    const amount = parseInt(this.data.reduceAmount, 10)
    const reason = (this.data.reduceReason || '').trim()
    if (!amount || amount <= 0) {
      toast.toast('请输入减免金额')
      return
    }
    if (amount > (this.data.fine.netAmount || 0)) {
      toast.toast('减免金额不能超过应缴金额')
      return
    }
    if (!reason) {
      toast.toast('请填写减免理由')
      return
    }
    this.setData({ submitting: true })
    api.post('/fines/' + this.data.id + '/reduce', { amount: String(amount), reason: reason },
      { loading: true })
      .then(() => {
        toast.success('减免申请已提交，等待审批')
        this.setData({ submitting: false, reduceOpen: false, reduceAmount: '', reduceReason: '' })
        this.load()
      })
      .catch(() => this.setData({ submitting: false }))
  },

  onPay() {
    if (this.data.paying) {
      return
    }
    toast.confirm('确认缴纳 ¥' + this.data.fine.amountText + ' ？', {
      title: '缴纳罚款',
      confirmText: '确认缴纳',
      danger: false
    }).then((ok) => {
      if (!ok) {
        return
      }
      this.setData({ paying: true })
      api.post('/fines/' + this.data.id + '/pay', {}, { loading: true })
        .then(() => {
          toast.success('缴纳成功')
          this.setData({ paying: false })
          this.load()
        })
        .catch(() => this.setData({ paying: false }))
    })
  },

  toProject() {
    if (this.data.fine) {
      wx.navigateTo({ url: '/pages/project/detail?id=' + this.data.fine.projectId })
    }
  }
})
