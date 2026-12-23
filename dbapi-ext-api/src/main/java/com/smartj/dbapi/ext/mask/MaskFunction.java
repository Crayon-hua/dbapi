package com.smartj.dbapi.ext.mask;

import java.util.Map;

/**
 * 列脱敏函数 SPI。
 */
public interface MaskFunction {

	String name();

	Object mask(Object value, Map<String, Object> context);
}
