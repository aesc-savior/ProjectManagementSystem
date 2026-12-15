const api = require('../../utils/request')
const auth = require('../../utils/auth')
const fmt = require('../../utils/format')
const toast = require('../../utils/toast')
const config = require('../../utils/config')

// wx.openDocument 支持的格式，其它格式只能提示用别的应用打开
const PREVIEWABLE = ['doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'pdf']

Page({
  data: {
    id: '',
    doc: null,
    loading: true,
    error: '',
    downloading: false
  },

  onLoad(options) {
    this.setData({ id: (options && options.id) || '' })
  },

  onShow() {
    if (!auth.isLogged()) {
      auth.redirectToLogin()
      return
    }
    this.load()
  },

  load() {
    if (!this.data.id) {
      this.setData({ loading: false, error: '缺少文档编号' })
      return Promise.resolve()
    }
    return api.get('/docs/' + this.data.id, {}, { silent: true })
      .then((data) => {
        const d = data.doc || {}
        d.timeText = fmt.shortTime(d.createTime)
        d.extText = (d.ext || 'FILE').toUpperCase()
        d.visText = d.visibility === 'PUBLIC' ? '公开' : (d.visibility === 'PROJECT' ? '项目成员可见' : '指定人员可见')
        d.canPreview = PREVIEWABLE.indexOf((d.ext || '').toLowerCase()) >= 0
        this.setData({ doc: d, loading: false, error: '' })
      })
      .catch((err) => this.setData({ loading: false, error: err.message }))
  },

  onDownload() {
    const d = this.data.doc
    if (!d || this.data.downloading) {
      return
    }
    this.setData({ downloading: true })
    wx.showLoading({ title: '下载中…', mask: true })
    wx.downloadFile({
      url: config.apiBase() + '/docs/' + d.id + '/file',
      header: { Authorization: 'Bearer ' + api.getToken() },
      success: (res) => {
        wx.hideLoading()
        this.setData({ downloading: false })
        if (res.statusCode !== 200) {
          toast.toast('下载失败（' + res.statusCode + '）')
          return
        }
        wx.openDocument({
          filePath: res.tempFilePath,
          showMenu: true,
          fail: () => toast.toast('该格式不支持在线预览，可先用电脑端打开')
        })
      },
      fail: () => {
        wx.hideLoading()
        this.setData({ downloading: false })
        toast.toast('下载失败，请检查网络或服务器地址')
      }
    })
  },

  onCopyName() {
    const d = this.data.doc
    if (d && d.name) {
      wx.setClipboardData({ data: d.name })
    }
  },

  toProject() {
    if (this.data.doc) {
      wx.navigateTo({ url: '/pages/project/detail?id=' + this.data.doc.projectId })
    }
  }
})
