package configuration;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.LinkedHashMap;

public final class Json{
	public static final class JsonParserException extends RuntimeException{
		public JsonParserException(String message){
			super(message);
		}
	}
	
	private final String s;
	private int pos;
	
	private Json(String s){
		this.s = s;
		this.pos = 0;
	}
	
	public static Object parse(String text){
		Json p = new Json(text);
		p.skipWhitespace();
		Object value = p.parseValue();
		p.skipWhitespace();
		if(p.pos != p.s.length()){
			throw new JsonParserException("Neocekivan sadrzaj nakon JSON vrijednosti na poziciji "+p.pos);
		}
		return value;
	}
	
	private Object parseValue(){
		skipWhitespace();
		if(pos >= s.length())
			throw new JsonParserException("Neocekivan kraj JSON ulaza");
		char c = s.charAt(pos);
		switch(c){
			case '{': return parseObject();
			case '[': return parseArray();
			case '"': return parseString();
			case 't': expect("true"); return Boolean.TRUE;
			case 'f': expect("false"); return Boolean.FALSE;
			case 'n': expect("null"); return null;
			default:
				if(c == '-' || Character.isDigit(c))
					return parseNumber();
				throw new JsonParserException("Neocekivan znak '"+c+"' na poziciji "+pos);
		}
	}
	
	private Map<String, Object> parseObject(){
		Map<String, Object> map = new LinkedHashMap<>();
		pos++;
		skipWhitespace();
		if(peek() == '}'){
			pos++;
			return map;
		}
		while(true){
			skipWhitespace();
			String key = parseString();
			skipWhitespace();
			if(peek() != ':')
				throw new JsonParserException("Ocekivani ':' na poziciji "+ pos);
			pos++;
			Object value = parseValue();
			map.put(key, value);
			skipWhitespace();
			char c = peek();
			if(c == ','){
				pos++;
				continue;
			}
			if(c == '}'){
				pos++;
				break;
			}
			throw new JsonParserException("Ocekivan ',' ili '}' na poziciji "+pos);
		}
		return map;
	}
	
	private List<Object> parseArray(){
		List<Object> list = new ArrayList<>();
		pos++;
		skipWhitespace();
		if(peek() == ']'){
			pos++;
			return list;
		}
		while(true){
			Object value = parseValue();
			list.add(value);
			skipWhitespace();
			char c = peek();
			if(c == ','){
				pos++;
				continue;
			}
			if(c == ']'){
				pos++;
				break;
			}
			throw new JsonParserException("Ocekivan ',' ili ']' na poziciji "+ pos);
		}
		return list;
	}
	
	private String parseString(){
		if(peek() != '"')
			throw new JsonParserException("Ocekivan navodnik na poziciji "+ pos);
		pos++;
		StringBuilder sb = new StringBuilder();
		while(true){
			if(pos >= s.length())
				throw new JsonParserException("Nezatvoren string u JSON-u");
			char c = s.charAt(pos++);
			if(c == '"')
				break;
			if(c == '\\'){
				if(pos >= s.length())
					throw new JsonParserException("Nezavrsen escape na kraju stringa");
				char esc = s.charAt(pos++);
				switch(esc){
					case '"' : sb.append('"'); break;
					case '\\' : sb.append('\\'); break;
					case '/' : sb.append('/'); break;
					case 'n' : sb.append('\n'); break;
					case 't' : sb.append('\t'); break;
					case 'r' : sb.append('\r'); break;
					case 'b' : sb.append('\b'); break;
					case 'f' : sb.append('\f'); break;
					case 'u':
						if(pos + 4 > s.length())
							throw new JsonParserException("Neispravan \\u escape");
						String hex = s.substring(pos, pos+4);
						sb.append((char)Integer.parseInt(hex, 16));
						pos+=4;
						break;
					default:
						throw new JsonParserException("Nepoznat escape '\\ "+ esc + "' na poziciji "+ pos);
				}
			}
			else{
				sb.append(c);
			}
		}
		return sb.toString();
	}
	
	private Object parseNumber(){
		int start = pos;
		if(peekAt(pos) == '-')
			pos++;
		while(pos < s.length() && Character.isDigit(s.charAt(pos)))
			pos++;
		boolean isDouble = false;
		if(pos < s.length() && s.charAt(pos) == '.'){
			isDouble = true;
			pos++;
			while(pos < s.length() && Character.isDigit(s.charAt(pos)))
				pos++;
		}
		if(pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')){
			isDouble = true;
			pos++;
			if(pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-'))
				pos++;
			while(pos < s.length() && Character.isDigit(s.charAt(pos)))
				pos++;
		}
		String number = s.substring(start, pos);
		if(isDouble)
			return Double.parseDouble(number);
		try{
			return Long.parseLong(number);
		}catch(NumberFormatException e){
			return Double.parseDouble(number);
		}
	}
	
	private void expect(String literal){
		if(pos + literal.length() > s.length() || !s.startsWith(literal, pos)){
			throw new JsonParserException("Ocekivano '"+literal+"' na poziciji "+pos);
		}
		pos += literal.length();
	}
	
	private char peek(){
		if(pos >= s.length())
			throw new JsonParserException("Neocekivan kraj JSON ulaza");
		return s.charAt(pos);
	}
	
	private char peekAt(int index){
		return index < s.length() ? s.charAt(index) : '\0';
	}
	
	private void skipWhitespace(){
		while(pos < s.length() && Character.isWhitespace(s.charAt(pos)))
			pos++;
	}
}