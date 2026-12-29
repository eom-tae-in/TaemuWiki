"""MySQL과 PostgreSQL 연결. 값은 명령줄 클라이언트가 보여 주는 글자 그대로 받아요."""
import re

class MySQL:
    key, name = 'mysql', 'MySQL'
    NUM = {0, 1, 2, 3, 4, 5, 8, 9, 13, 246}
    def __init__(s, db=None, port=13306, user='root'):
        import pymysql, struct
        from pymysql import err
        s.pymysql = pymysql
        def raiser(data):
            errno = struct.unpack('<h', data[1:3])[0]
            state = data[4:9].decode() if data[3:4] == b'#' else 'HY000'
            msg = data[9:].decode('utf-8', 'replace') if data[3:4] == b'#' else data[3:].decode('utf-8', 'replace')
            e = err.error_map.get(errno, err.OperationalError)(errno, msg); e.sqlstate = state
            raise e
        import pymysql.protocol as pr
        pr.err.raise_mysql_exception = raiser
        s.c = pymysql.connect(host='127.0.0.1', port=port, user=user, password='lab', database=db,
                              charset='utf8mb4', autocommit=True, conv={}, init_command="SET time_zone='+00:00'")
        s.db = db
        s.pid = s.c.thread_id()
        s.version = s.c.get_server_info()
    def run(s, q):
        cur = s.c.cursor()
        try:
            cur.execute(q)
        except s.pymysql.err.Error as e:
            return dict(kind='error', text=f'ERROR {e.args[0]} ({getattr(e, "sqlstate", "HY000")}): {e.args[1]}')
        warn = cur.warning_count if hasattr(cur, 'warning_count') else 0
        if cur.description:
            cs = [d[0] for d in cur.description]
            num = [d[1] in s.NUM for d in cur.description]
            rows = [[s.val(v) for v in r] for r in cur.fetchall()]
            res = dict(kind='rows', cols=cs, num=num, rows=rows)
        else:
            n = cur.rowcount
            info = s.c._result.message[1:].decode() if getattr(s.c, '_result', None) and s.c._result.message else ''
            t = f'Query OK, {n} row{"" if n == 1 else "s"} affected'
            if info: t += f' ({info.strip()})'
            res = dict(kind='ok', text=t, n=n)
        if warn and not re.match(r'(?i)\s*explain', q):
            c2 = s.c.cursor(); c2.execute('SHOW WARNINGS')
            res['warnings'] = [f'{a.decode() if isinstance(a, bytes) else a} {b if isinstance(b, str) else b}: {m}' for a, b, m in c2.fetchall()]
        return res
    @staticmethod
    def val(v):
        if v is None: return None
        if isinstance(v, bytes):
            return '0x' + v.hex().upper()
        return str(v)
    def close(s): s.c.close()

class PG:
    key, name = 'pg', 'PostgreSQL'
    NUM = {20, 21, 23, 26, 700, 701, 1700}
    def __init__(s, db='postgres', port=15432, user='postgres'):
        import psycopg
        s.pg = psycopg
        s.c = psycopg.connect(host='127.0.0.1', port=port, user=user, password='lab', dbname=db, autocommit=True,
                              options='-c timezone=UTC')
        s.db = db; s.pid = s.c.info.backend_pid
        v = s.c.info.server_version; s.version = f'{v // 10000}.{v % 10000}'
        s.notes = []
        s.c.add_notice_handler(lambda d: s.notes.append(f'{d.severity_nonlocalized}:  {d.message_primary}'))
    def run(s, q):
        s.notes.clear()
        cur = s.c.cursor()
        try:
            cur.execute(q)
        except s.pg.Error as e:
            d = e.diag
            t = f'ERROR:  {d.message_primary or str(e)}'
            if d.message_detail: t += f'\nDETAIL:  {d.message_detail}'
            if d.message_hint: t += f'\nHINT:  {d.message_hint}'
            if d.context and False: t += f'\nCONTEXT:  {d.context}'
            t += f'\n(SQLSTATE {d.sqlstate})'
            return dict(kind='error', text=t)
        r = cur.pgresult
        if cur.description:
            cs = [d.name for d in cur.description]
            num = [d.type_code in s.NUM for d in cur.description]
            rows = [[None if r.get_value(i, j) is None else r.get_value(i, j).decode() for j in range(r.nfields)] for i in range(r.ntuples)]
            res = dict(kind='rows', cols=cs, num=num, rows=rows, tag=cur.statusmessage)
        else:
            res = dict(kind='ok', text=cur.statusmessage or 'OK', n=cur.rowcount)
        if s.notes: res['warnings'] = list(s.notes)
        return res
    def close(s): s.c.close()
