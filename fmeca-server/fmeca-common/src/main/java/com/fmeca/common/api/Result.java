package com.fmeca.common.api;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结构。
 * 业务异常时 HTTP 仍为 200，由 code 区分（前端按 code 提示）。
 * 参数校验失败时 HTTP 400 + field 错误列表（见 GlobalExceptionHandler）。
 */
@Data
public class Result<T> implements Serializable {

    /** 业务码：0=成功，其它=错误 */
    private String code;
    private String msg;
    private T data;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.setCode("0");
        r.setMsg("操作成功");
        r.setData(data);
        return r;
    }

    public static <T> Result<T> error(String code, String msg) {
        return error(code, msg, null);
    }

    /** 错误码 + 结构化数据（如参数校验的字段错误列表） */
    public static <T> Result<T> error(String code, String msg, T data) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMsg(msg);
        r.setData(data);
        return r;
    }
}