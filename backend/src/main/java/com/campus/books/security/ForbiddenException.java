package com.campus.books.security;

/** 已登录但无权限（如普通用户调用管理员接口），由全局异常处理转 403。 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) { super(message); }
}
