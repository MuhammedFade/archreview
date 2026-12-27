import { describe, expect, it } from 'vitest';
import { EMPTY_INTAKE, fromServer, impliedClassification, isAllowedDiagram, reviewFlags, sectionGaps, toServer } from '../lib/intake';

describe('intake helpers', () => {
  it('picks the most sensitive classification the data types imply', () => {
    expect(impliedClassification([])).toBeNull();
    expect(impliedClassification(['PUBLIC'])).toBe('PUBLIC');
    expect(impliedClassification(['INTERNAL', 'PERSONAL_DATA'])).toBe('CONFIDENTIAL');
    expect(impliedClassification(['CONFIDENTIAL', 'HEALTH'])).toBe('RESTRICTED');
  });

  it('lists every section as open on an empty intake', () => {
    const gaps = sectionGaps(EMPTY_INTAKE);
    ['problem', 'solution', 'tags', 'ai', 'dataflow', 'encryption'].forEach((s) => expect(gaps[s].length).toBeGreaterThan(0));
    expect(gaps.diagram).toEqual([]);
  });

  it('asks the AI follow-ups only when the solution uses AI', () => {
    expect(sectionGaps({ ...EMPTY_INTAKE, usesAi: false }).ai).toEqual([]);
    const ai = sectionGaps({ ...EMPTY_INTAKE, usesAi: true }).ai;
    expect(ai).toContain('The model or AI service');
    expect(ai).toContain('Processing only or training');
  });

  it('drops the AI and storage answers when the answer is no, and blanks become null', () => {
    const body = toServer({
      ...EMPTY_INTAKE,
      requirements: '  SSO  ',
      usesAi: false,
      ai: { ...EMPTY_INTAKE.ai, model: 'left over' },
      storesData: false,
      connections: [{ source: 'A', destination: 'B', protocol: 'HTTPS', port: '', data: '' },
        { source: '', destination: '', protocol: '', port: '', data: '' }],
    });
    expect(body.requirements).toBe('SSO');
    expect(body.assumptions).toBeNull();
    expect(body.ai).toBeNull();
    expect(body.storage).toBeNull();
    expect(body.connections).toEqual([{ source: 'A', destination: 'B', protocol: 'HTTPS', port: null, data: null }]);
  });

  it('fills missing keys from the server so the form can bind to them', () => {
    const i = fromServer({ requirements: 'x', ai: { model: 'm' }, connections: [{ source: 'a' }] });
    expect(i.requirements).toBe('x');
    expect(i.ai.modelTypes).toEqual([]);
    expect(i.connections[0].port).toBe('');
    expect(fromServer(null).transit.minimumTls).toBe('');
  });

  it('flags answers reviewers should look at', () => {
    const flags = reviewFlags({
      ...EMPTY_INTAKE,
      dataTypes: ['CONFIDENTIAL'],
      userTypes: ['EXTERNAL'],
      accessMethods: ['PUBLIC_INTERNET'],
      usesAi: true,
      ai: { ...EMPTY_INTAKE.ai, dataUse: 'TRAINING_OR_FINE_TUNING', sensitiveDataShared: true },
      storesData: true,
      storage: { ...EMPTY_INTAKE.storage, encryptionLevels: ['NONE'] },
      transit: { minimumTls: 'TLS_1_1_OR_OLDER' },
    });
    expect(flags).toHaveLength(6);
    expect(reviewFlags({ ...EMPTY_INTAKE, usesAi: false, transit: { minimumTls: 'TLS_1_3' } })).toEqual([]);
  });

  it('accepts only PDF, PNG and JPG diagrams', () => {
    ['a.pdf', 'b.PNG', 'c.jpg', 'd.jpeg'].forEach((n) => expect(isAllowedDiagram(n)).toBe(true));
    ['a.docx', 'b.vsdx', 'c.svg', 'd.pdf.exe', 'noext', ''].forEach((n) => expect(isAllowedDiagram(n)).toBe(false));
  });
});
