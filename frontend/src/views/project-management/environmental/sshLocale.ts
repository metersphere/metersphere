import { cloneDeep } from 'lodash-es';

export const SSH_CONFIG_TAB_NAME = 'SSH配置';

const sshLabelKeys = new Map([
  ['服务器名或 IP', 'project.environmental.ssh.server'],
  ['端口', 'project.environmental.ssh.port'],
  ['用户名', 'project.environmental.database.username'],
  ['密码', 'project.environmental.database.password'],
  ['其他配置', 'project.environmental.ssh.otherSettings'],
  ['链接超时(ms)', 'project.environmental.ssh.connectionTimeout'],
  ['是否使用返回码', 'project.environmental.ssh.checkExitCode'],
  ['是否使用tty模式', 'project.environmental.ssh.useTty'],
  ['是否打印标准错误', 'project.environmental.ssh.printStderr'],
]);

interface SshFormRule {
  title?: string;
  children?: (SshFormRule | string)[];
}

export function localizeSshFormRules(rules: SshFormRule[], t: (key: string) => string) {
  function translate(text: string) {
    const key = sshLabelKeys.get(text);
    return key ? t(key) : text;
  }

  function localize(nodes: (SshFormRule | string)[]) {
    nodes.forEach((node, index) => {
      if (typeof node === 'string') {
        nodes[index] = translate(node);
      } else if (node) {
        if (typeof node.title === 'string') {
          node.title = translate(node.title);
        }
        if (Array.isArray(node.children)) {
          localize(node.children);
        }
      }
    });
  }

  const localizedRules = cloneDeep(rules);
  localize(localizedRules);
  return localizedRules;
}
