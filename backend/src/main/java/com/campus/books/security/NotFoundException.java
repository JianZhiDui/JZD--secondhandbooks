package com.campus.books.security;

/** 资源不存在（或已禁用/删除不对外展示），由全局异常处理转 404。 */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
