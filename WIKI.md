# SoraGuard Wiki

## 1. Cau hinh quyen han (`config.yml`)

```yaml
security:
  owners:
    - "_zjuq"
    - "Mikundz"
  admins:
    - "Keran1234"
    - "Lunaria_"
```

- **Owners:** Toan quyen he thong, khong bi chan boi bat ky lop bao ve nao va la nhung nguoi duy nhat co quyen go Security Ban.
- **Admins:** Duoc giu OP va dung moi lenh binh thuong (ke ca WorldEdit, Claim, CoreProtect rollback, moderation...), chi bi chan cap OP/quyen ngang OP, `clear*` va xoa kinh te/PlayerPoints ve 0.

## 2. Lenh quan tri (Chi danh cho Owner online)

- `/soraguard unban <player>` (alias `/sg`, `/guard`) — Go Security Ban.
- `/soraguard list` — Xem danh sach tai khoan dang bi Security Ban.
- `/soraguard status` — Xem danh sach Owner/Admin va so tai khoan dang bi ban.
- `/soraguard reload` — Tai lai `config.yml`.

## 3. Bat canh bao Discord Webhook

Trong `config.yml`, bat `discord.enabled: true` va dan link Webhook vao `discord.webhook-url`, sau do chay `/soraguard reload`.
