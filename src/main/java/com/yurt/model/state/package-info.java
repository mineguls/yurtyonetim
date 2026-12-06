/**
 * State (Durum) deseni: izin talebinin yaşam döngüsü.
 * <pre>
 *            onayla            iptal (izin başlamadıysa)
 * Beklemede ─────────► Onaylandı ─────────► İptal Edildi
 *     │  │
 *     │  └── reddet ──► Reddedildi   (son durum)
 *     └───── iptal ───► İptal Edildi (son durum)
 * </pre>
 */
package com.yurt.model.state;
