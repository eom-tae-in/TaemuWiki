/** 코드 패널에 보일 파일 이름. 같은 이름의 파일이 함께 나오면 폴더까지 붙여 구별한다. */
export function displayFileName(file: string, shownFiles: string[]): string {
  const parts = file.split('/');
  const name = parts.at(-1) ?? file;
  const isAmbiguous = shownFiles.some((other) => other !== file && other.split('/').at(-1) === name);
  return isAmbiguous ? parts.slice(-2).join('/') : name;
}
