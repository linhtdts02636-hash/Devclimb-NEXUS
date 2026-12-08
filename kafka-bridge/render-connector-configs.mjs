// Fills the connector templates from .env and the Cypher files, writing generated/*.json for Confluent Cloud.
// Usage: node render-connector-configs.mjs
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const bridgeDirectory = dirname(fileURLToPath(import.meta.url));

const sourceTables = [
  'users',
  'community',
  'puzzle',
  'post',
  'ptag',
  'ctag',
  'tag',
  'ptag_puzzle',
  'ctag_community',
  'post_tag',
  'follow',
  'user_community',
  'reaction',
  'submission',
];

function readEnvironmentFile(path) {
  if (!existsSync(path)) {
    throw new Error(`Missing ${path}. Copy .env.example to .env and fill it in.`);
  }
  const values = {};
  for (const line of readFileSync(path, 'utf8').split(/\r?\n/)) {
    const trimmedLine = line.trim();
    if (trimmedLine === '' || trimmedLine.startsWith('#')) {
      continue;
    }
    const separatorIndex = trimmedLine.indexOf('=');
    const key = trimmedLine.slice(0, separatorIndex).trim();
    const value = trimmedLine.slice(separatorIndex + 1).trim().replace(/^(['"])(.*)\1$/, '$2');
    values[key] = value;
  }
  return values;
}

function topicName(topicPrefix, table) {
  return `${topicPrefix}.public.${table}`;
}

function buildCypherTopicMap(topicPrefix) {
  const cypherTopicMap = {};
  for (const table of sourceTables) {
    const cypherPath = join(bridgeDirectory, 'cypher', 'topics', `${table}.cypher`);
    cypherTopicMap[topicName(topicPrefix, table)] = readFileSync(cypherPath, 'utf8').trim();
  }
  return JSON.stringify(cypherTopicMap);
}

// Substitutes on parsed values so passwords with quotes or backslashes stay valid JSON.
function renderTemplate(templateName, variables) {
  const template = JSON.parse(readFileSync(join(bridgeDirectory, 'connectors', templateName), 'utf8'));
  const missingVariables = new Set();
  const rendered = {};
  for (const [key, value] of Object.entries(template)) {
    rendered[key] = value.replace(/\$\{(\w+)\}/g, (placeholder, variableName) => {
      const variableValue = variables[variableName];
      if (variableValue === undefined || variableValue === '') {
        missingVariables.add(variableName);
        return placeholder;
      }
      return variableValue;
    });
  }
  if (missingVariables.size > 0) {
    throw new Error(`${templateName}: missing values for ${[...missingVariables].join(', ')}`);
  }
  return rendered;
}

const environment = readEnvironmentFile(join(bridgeDirectory, '.env'));
const topicPrefix = environment.TOPIC_PREFIX || 'nexus';
const variables = {
  ...environment,
  TOPIC_PREFIX: topicPrefix,
  TABLE_INCLUDE_LIST: sourceTables.map((table) => `public.${table}`).join(','),
  TOPIC_LIST: sourceTables.map((table) => topicName(topicPrefix, table)).join(','),
  CYPHER_TOPIC_MAP: buildCypherTopicMap(topicPrefix),
};

const outputDirectory = join(bridgeDirectory, 'generated');
mkdirSync(outputDirectory, { recursive: true });
for (const [templateName, outputName] of [
  ['postgres-source.template.json', 'postgres-source.json'],
  ['neo4j-sink.template.json', 'neo4j-sink.json'],
]) {
  const outputPath = join(outputDirectory, outputName);
  writeFileSync(outputPath, `${JSON.stringify(renderTemplate(templateName, variables), null, 2)}\n`);
  console.log(`Wrote ${outputPath}`);
}
