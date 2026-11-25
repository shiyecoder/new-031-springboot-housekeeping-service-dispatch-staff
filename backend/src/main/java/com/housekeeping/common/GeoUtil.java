package com.housekeeping.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 地址坐标解析（演示用的轻量地理编码）。
 * 真实项目应接地图服务；这里用内置地址库 + 稳定散列兜底，保证「距离」有确定值、可复现。
 */
public final class GeoUtil {

    /** 杭州主城区常用地址 → 坐标（与 sql 中测试数据的地址一一对应） */
    private static final Map<String, double[]> KNOWN = new LinkedHashMap<>();

    static {
        KNOWN.put("文三路", new double[]{30.2795, 120.1301});
        KNOWN.put("古墩路", new double[]{30.2901, 120.1102});
        KNOWN.put("湖墅南路", new double[]{30.3055, 120.1501});
        KNOWN.put("钱江路", new double[]{30.2401, 120.1902});
        KNOWN.put("江南大道", new double[]{30.2081, 120.2101});
        KNOWN.put("文一西路", new double[]{30.2903, 120.0502});
        KNOWN.put("莫干山路", new double[]{30.3121, 120.1402});
    }

    private GeoUtil() {
    }

    /** 解析地址坐标；无法识别时按地址字符串散列出杭州中心附近 0.08 度内的稳定点 */
    public static double[] resolve(String address) {
        if (address != null) {
            for (Map.Entry<String, double[]> e : KNOWN.entrySet()) {
                if (address.contains(e.getKey())) {
                    return e.getValue();
                }
            }
            int h = Math.abs(address.hashCode());
            return new double[]{30.2741 + (h % 160 - 80) / 1000.0, 120.1551 + (h / 7 % 160 - 80) / 1000.0};
        }
        return new double[]{30.2741, 120.1551};
    }

    /** 球面距离（米），Haversine 公式 */
    public static int distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return (int) Math.round(r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }
}
