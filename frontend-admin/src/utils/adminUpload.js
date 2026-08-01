import request from '../api/request'

/** 管理端 multipart 上传，返回后端存储路径或 OSS 完整 URL */
export function postAdminFile(url, file) {
  const fd = new FormData()
  fd.append('file', file)
  return request.post(url, fd)
}
