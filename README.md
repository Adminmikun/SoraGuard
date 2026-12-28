# SoraGuard v1.0.0

Plugin bao mat nhe danh cho **Paper / Leaf 1.21+ / 26.2 (Java 21/25)**, tap trung 3 lop bao ve loi:

1. **Anti-OP & Chong leo thang quyen ngang OP (Security Ban kep):**
   - Phan quyen bang ten nguoi choi (`owners` & `admins`) trong `config.yml`.
   - Bat ky ai ngoai `owners` (ke ca Admin hoac Console bi backdoor chiem) co cap `op` hoac quyen `*`, `essentials.*`, `luckperms.*`, `group.owner`, `group.admin` -> tu dong De-OP, go quyen va **Security Ban ca nguoi cap lan nguoi nhan**.
   - Hook truc tiep vao **LuckPerms API (`NodeAddEvent`)** + **Watchdog quet OP dinh ky** moi 2 giay de bat backdoor goi thang code Java.
   - **Security Ban doc lap (SQLite WAL):** Chan ca Console lan Staff go ban (`/pardon`, `/unban`). Chi co **Owner dang online** chay `/soraguard unban <player>` moi go duoc.
2. **Chong `clear*`:** Chan sach `clear`, `eclear`, `ci`, `eci`, `clearinventory`, `eclearinventory` (ke ca dang `minecraft:clear`, `essentials:clear`) ngoai `owners`.
3. **Chong xoa kinh te & PlayerPoints ve 0:** Chan `eco`/`eeco` dung `**`, `*`, `reset`, `set ... 0` va `points`/`playerpoints`/`p`/`soracoin` dung `reset`, `*`, `set ... 0` ngoai `owners`.

## Huong dan Build (Maven / Termux)

```bash
mvn clean package
```

File `.jar` se nam tai `target/SoraGuard-1.0.0.jar`. Copy vao thu muc `plugins/` va khoi dong lai server.
