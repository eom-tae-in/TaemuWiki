# 파일 하나를 리눅스 페이지 캐시에서 내보내요(깨끗한 페이지만, root 불필요). 사용법: python3 evict.py 파일
import os, sys
fd = os.open(sys.argv[1], os.O_RDONLY)
os.fsync(fd)                                        # 더러운 페이지가 있으면 먼저 디스크로
os.posix_fadvise(fd, 0, 0, os.POSIX_FADV_DONTNEED)  # "이 파일 캐시는 이제 필요 없어요"
os.close(fd)
